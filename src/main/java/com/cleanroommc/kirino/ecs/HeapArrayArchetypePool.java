package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * Row indices remain stable while guarded, including across all packed groups.
 */
final class HeapArrayArchetypePool extends ArchetypeDataPool {

    /**
     * Bindings can change order across a reset. Every reused row must be fully written before publication.
     */
    record Storage(int capacity, Map<SchemaLayout, Object[]> allocations) {
    }

    private final Map<Class<?>, ColumnBinding> byClass = new Reference2ObjectOpenHashMap<>();
    private final ColumnBinding[] bindings;

    private final RowStorage[] storage;
    private final int maxCapacity;

    /**
     * Scratch indexed by component binding. Clear it before leaving insertion.
     */
    private final @Nullable CleanComponent[] insertionValues;
    private final Int2IntOpenHashMap entityRows = new Int2IntOpenHashMap();

    /**
     * Only occupied rows have a valid ID. Every int, including zero, is a legal ID.
     */
    private int[] rowEntities;
    private final PoolRows rows;
    private final Map<HeapArrayArchetypePool, TransferPlan> transfers = new Reference2ObjectOpenHashMap<>();
    private int executions;

    HeapArrayArchetypePool(ComponentRegistry registry, List<Class<? extends CleanComponent>> components, int initSize) {
        this(registry, components, initSize, null);
    }

    HeapArrayArchetypePool(
            ComponentRegistry registry,
            List<Class<? extends CleanComponent>> components,
            int initSize,
            @Nullable Storage recycled) {

        super(registry, components, initSize);
        int maximum = PoolCapacity.MAX_CAPACITY;
        for (Class<? extends CleanComponent> type : components) {
            for (PackedLayout group : registry.getLayout(type).packedLayouts().elements()) {
                maximum = Math.min(maximum, PoolCapacity.maxPackedRows(group.stride()));
            }
        }

        maxCapacity = maximum;
        Preconditions.checkArgument(initSize <= maxCapacity, "Initial capacity exceeds the packed row limit.");

        entityRows.defaultReturnValue(-1);
        if (recycled != null) {
            currentSize = recycled.capacity();
            entityRows.ensureCapacity(currentSize);
        }

        rows = new PoolRows(currentSize);
        rowEntities = new int[currentSize];
        bindings = new ColumnBinding[components.size()];
        insertionValues = new CleanComponent[components.size()];
        List<RowStorage> allocations = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            Class<? extends CleanComponent> type = components.get(i);
            SchemaLayout layout = registry.getLayout(type);
            ColumnBinding binding = new ColumnBinding(layout, registry.getCodec(type), recycled == null ? initSize : 0, i);
            if (recycled != null) {
                Object[] buffers = Preconditions.checkNotNull(recycled.allocations().get(layout));
                for (int j = 0; j < binding.storage.length; j++) {
                    binding.storage[j].replaceStorage(buffers[j], currentSize);
                }
            }

            Preconditions.checkArgument(byClass.putIfAbsent(type, binding) == null,
                    "Duplicate component type \"%s\" in archetype.", type);

            bindings[i] = binding;
            allocations.addAll(Arrays.asList(binding.storage));
        }

        storage = allocations.toArray(RowStorage[]::new);
    }

    /**
     * Called after the last destroy callback, with all executions drained.
     */
    synchronized Storage detachStorage() {
        requireStructuralAccess();

        Map<SchemaLayout, Object[]> allocations = new IdentityHashMap<>();
        for (ColumnBinding binding : bindings) {
            Object[] buffers = new Object[binding.storage.length];
            for (int i = 0; i < buffers.length; i++) {
                buffers[i] = binding.storage[i].detachStorage();
            }

            allocations.put(binding.layout, buffers);
        }

        return new Storage(currentSize, allocations);
    }

    @Override
    boolean containsEntity(int entityID) {
        return entityRows.containsKey(entityID);
    }

    @Override
    int getEntityRow(int entityID) {
        return row(entityID);
    }

    @Override
    CleanComponent getComponent(int entityID, Class<? extends CleanComponent> component) {
        ColumnBinding binding = binding(component);
        return (CleanComponent) binding.codec.read(binding, row(entityID));
    }

    @Override
    void setComponent(int entityID, CleanComponent component) {
        Preconditions.checkNotNull(component);

        ColumnBinding binding = binding(component.getClass());
        binding.codec.write(component, binding, row(entityID));
    }

    @Override
    synchronized void addEntity(int entityID, CleanComponent[] components) {
        insert(entityID, components, false);
    }

    @Override
    synchronized void addValidatedEntity(int entityID, CleanComponent[] components) {
        insert(entityID, components, true);
    }

    private void insert(int entityID, CleanComponent[] components, boolean validated) {
        requireStructuralAccess();
        Preconditions.checkNotNull(components);
        Preconditions.checkArgument(!entityRows.containsKey(entityID), "Entity \"%s\" already exists.", entityID);

        int componentSize = components.length;
        Preconditions.checkArgument(componentSize == bindings.length, "Component count doesn't match archetype.");

        if (componentSize == 1) {
            CleanComponent value = Preconditions.checkNotNull(components[0]);
            ColumnBinding binding = binding(value.getClass());
            if (!validated) {
                binding.codec.validate(value);
            }

            int row = nextInsertionRow();
            binding.codec.writeValidated(value, binding, row);
            publishEntity(entityID, row);
            return;
        }

        try {
            for (int i = 0; i < componentSize; i++) {
                CleanComponent component = components[i];
                Preconditions.checkNotNull(component);

                ColumnBinding binding = binding(component.getClass());
                int index = binding.componentIndex;
                Preconditions.checkArgument(insertionValues[index] == null,
                        "Duplicate component type \"%s\".", component.getClass());

                if (!validated) {
                    binding.codec.validate(component);
                }
                insertionValues[index] = component;
            }

            int row = nextInsertionRow();
            for (int i = 0; i < bindings.length; i++) {
                ColumnBinding binding = bindings[i];

                binding.codec.writeValidated(Preconditions.checkNotNull(insertionValues[i]), binding, row);
            }

            publishEntity(entityID, row);
        } finally {
            Arrays.fill(insertionValues, null);
        }
    }

    @Override
    synchronized void addEntityFrom(int entityID, ArchetypeDataPool source, @Nullable CleanComponent addition) {
        requireStructuralAccess();

        if (!(source instanceof HeapArrayArchetypePool sourcePool) || sourcePool.componentRegistry != componentRegistry) {
            throw new IllegalArgumentException("Transfer requires heap pools from the same component registry.");
        }

        sourcePool.requireStructuralAccess();
        Preconditions.checkArgument(!entityRows.containsKey(entityID), "Entity \"%s\" already exists.", entityID);

        int sourceRow = sourcePool.row(entityID);
        TransferPlan plan = transfers.get(sourcePool);
        if (plan == null) {
            plan = new TransferPlan(sourcePool, this);
            transfers.put(sourcePool, plan);
        }

        if (plan.addition == null) {
            Preconditions.checkArgument(addition == null, "REMOVE transfer doesn't accept an added component.");
        } else {
            Preconditions.checkArgument(
                    addition != null
                            && addition.getClass() == plan.addition.layout.javaClass(),
                    "Added component doesn't match target archetype.");

            plan.addition.codec.validate(addition);
        }

        int targetRow = nextInsertionRow();
        if (plan.addition != null) {
            plan.addition.codec.writeValidated(Preconditions.checkNotNull(addition), plan.addition, targetRow);
        }

        for (int i = 0; i < plan.sources.length; i++) {
            plan.sources[i].copyTo(sourceRow, plan.targets[i], targetRow);
        }

        publishEntity(entityID, targetRow);
    }

    private int nextInsertionRow() {
        int row = rows.nextRow();
        if (row >= currentSize) {
            if (row >= maxCapacity) {
                throw new OutOfMemoryError("Required pool capacity exceeds the supported row limit.");
            }

            resize(Math.min(maxCapacity, PoolCapacity.grow(currentSize, row + 1)));
        }

        return row;
    }

    private void publishEntity(int entityID, int row) {
        entityRows.put(entityID, row);
        rowEntities[row] = entityID;
        rows.occupy(row);
    }

    /**
     * Shared layouts have the same physical storage order. Each group is copied once per row.
     */
    private static final class TransferPlan {

        private final RowStorage[] sources;
        private final RowStorage[] targets;
        private final @Nullable ColumnBinding addition;

        private TransferPlan(HeapArrayArchetypePool source, HeapArrayArchetypePool target) {
            ColumnBinding missing = null;
            int count = 0;
            for (ColumnBinding destination : target.bindings) {
                ColumnBinding origin = source.byClass.get(destination.layout.javaClass());
                if (origin == null) {
                    Preconditions.checkArgument(missing == null, "Transfer adds more than one component.");

                    missing = destination;
                } else {
                    Preconditions.checkArgument(origin.layout == destination.layout,
                            "Shared component layouts don't match.");

                    count = Math.addExact(count, origin.storage.length);
                }
            }

            Preconditions.checkArgument(
                    source.bindings.length == target.bindings.length + (missing == null ? 1 : -1),
                    "Transfer must add or remove exactly one component.");

            addition = missing;
            sources = new RowStorage[count];
            targets = new RowStorage[count];
            int offset = 0;
            for (ColumnBinding destination : target.bindings) {
                ColumnBinding origin = source.byClass.get(destination.layout.javaClass());
                if (origin != null) {
                    System.arraycopy(origin.storage, 0, sources, offset, origin.storage.length);
                    System.arraycopy(destination.storage, 0, targets, offset, destination.storage.length);
                    offset += origin.storage.length;
                }
            }
        }
    }

    @Override
    synchronized void removeEntity(int entityID) {
        requireStructuralAccess();

        int row = row(entityID);
        entityRows.remove(entityID);
        rows.release(row);
    }

    @Override
    synchronized void trimCapacity() {
        requireStructuralAccess();

        int target = PoolCapacity.shrink(currentSize, rows.limit, initSize);
        if (target != currentSize) {
            resize(target);
        }
    }

    @Override
    synchronized void prepareInsertions(int count) {
        int live = entityRows.size();
        if (count <= currentSize - live || count > maxCapacity - live) {
            return;
        }

        int required = live + count;
        int capacity = live == 0 ? required : Math.min(maxCapacity, PoolCapacity.grow(currentSize, required));
        reserveCapacity(capacity);
        entityRows.ensureCapacity(required);
    }

    @Override
    synchronized void reserveCapacity(int capacity) {
        requireStructuralAccess();

        PoolCapacity.validateRequested(capacity);
        Preconditions.checkArgument(capacity <= maxCapacity, "Requested capacity exceeds the packed row limit.");

        if (capacity > currentSize) {
            resize(capacity);
        }
    }

    /**
     * Structural access excludes workers. All retained views see the new capacity
     * only after every allocation has succeeded.
     */
    private void resize(int size) {
        int[] nextFree = Arrays.copyOf(rows.nextFree, size);
        int[] previousFree = Arrays.copyOf(rows.previousFree, size);
        int[] nextEntities = Arrays.copyOf(rowEntities, size);
        RowStorage.resizeAll(storage, size);

        rows.nextFree = nextFree;
        rows.previousFree = previousFree;
        rowEntities = nextEntities;
        currentSize = size;
    }

    @Override
    synchronized void beginExecution() {
        executions++;
    }

    @Override
    synchronized void endExecution() {
        Preconditions.checkState(executions != 0, "No active pool execution.");

        executions--;
    }

    private void requireStructuralAccess() {
        Preconditions.checkState(executions == 0, "Structural changes aren't allowed while jobs use this pool.");
    }

    private int row(int entityID) {
        int row = entityRows.get(entityID);
        Preconditions.checkArgument(row >= 0, "Unknown entity with \"entityID\"=%s.", entityID);

        return row;
    }

    private ColumnBinding binding(Class<?> component) {
        ColumnBinding binding = byClass.get(Preconditions.checkNotNull(component));
        Preconditions.checkArgument(binding != null,
                "Component type \"%s\" isn't stored in this archetype.", component);

        return binding;
    }

    @Override
    PrimitiveArray getArray(Class<? extends CleanComponent> component, String... path) {
        ColumnBinding binding = binding(component);
        return binding.column(binding.layout.resolve(path));
    }

    @Override
    PrimitiveArray getArray(Class<? extends CleanComponent> component, SchemaLayout.Column column) {
        return binding(component).column(column);
    }

    @Override
    PoolRows getRows() {
        return rows;
    }

    @Override
    int getEntityID(int index) {
        Preconditions.checkState(rows.isOccupied(index), "No entity at \"index\"=%s.", index);

        return rowEntities[index];
    }

    @Override
    String getSnapshot() {
        return PoolSnapshot.format(getClass().getSimpleName(), bindings, currentSize);
    }
}
