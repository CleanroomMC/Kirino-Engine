package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;

final class FixedStepHeapPool extends ArchetypeDataPool {

    @Override
    int getEntityRow(int entityID) {
        return row(entityID);
    }
    private final int growStep;
    private final int shrinkStep;
    private final Map<Class<?>, ColumnBinding> byClass = new Reference2ObjectOpenHashMap<>();
    private final ColumnBinding[] bindings;
    private final RowStorage[] storage;
    private final CleanComponent[] insertionValues;
    private final Int2IntOpenHashMap entityRows = new Int2IntOpenHashMap();
    private final Int2IntOpenHashMap rowEntities = new Int2IntOpenHashMap();
    private final IntArrayList freeRows = new IntArrayList();
    private int rowLimit;
    private int executions;

    FixedStepHeapPool(
            ComponentRegistry registry,
            List<Class<? extends CleanComponent>> components,
            int initSize,
            int growStep,
            int shrinkStep) {

        super(registry, components, initSize);
        this.growStep = growStep;
        this.shrinkStep = shrinkStep;
        if (initSize < 0 || growStep <= 0 || shrinkStep <= 0) {
            throw new IllegalArgumentException("Invalid pool capacity or resize step.");
        }

        entityRows.defaultReturnValue(-1);
        bindings = new ColumnBinding[components.size()];
        insertionValues = new CleanComponent[components.size()];
        List<RowStorage> allocations = new ArrayList<>();
        for (int i = 0; i < components.size(); i++) {
            Class<? extends CleanComponent> type = components.get(i);
            ColumnBinding binding = new ColumnBinding(registry.getLayout(type), registry.getCodec(type), initSize, i);
            if (byClass.putIfAbsent(type, binding) != null) {
                throw new IllegalArgumentException("Duplicate component in archetype: " + type.getName() + ".");
            }

            bindings[i] = binding;
            allocations.addAll(Arrays.asList(binding.storage));
        }

        storage = allocations.toArray(RowStorage[]::new);
    }

    @Override
    void addEntityFrom(int entityID, @NonNull ArchetypeDataPool source, @Nullable CleanComponent addition) {
        CleanComponent[] values = new CleanComponent[components.size()];
        for (int i = 0; i < values.length; i++) {
            Class<? extends CleanComponent> type = components.get(i);
            values[i] = addition != null && addition.getClass() == type ? addition : source.getComponent(entityID, type);
        }

        addEntity(entityID, values);
    }

    @Override
    boolean containsEntity(int entityID) {
        return entityRows.containsKey(entityID);
    }

    @Override
    @NonNull
    CleanComponent getComponent(int entityID, @NonNull Class<? extends @NonNull CleanComponent> component) {
        ColumnBinding binding = binding(component);
        return (CleanComponent) binding.codec.read(binding, row(entityID));
    }

    @Override
    void setComponent(int entityID, @NonNull CleanComponent component) {
        Preconditions.checkNotNull(component);

        ColumnBinding binding = binding(component.getClass());
        binding.codec.write(component, binding, row(entityID));
    }

    @Override
    synchronized void addEntity(int entityID, @NonNull CleanComponent @NonNull [] components) {
        requireStructuralAccess();
        Preconditions.checkNotNull(components);

        if (entityRows.containsKey(entityID)) {
            throw new IllegalArgumentException("Entity already exists: " + entityID + ".");
        }

        int componentSize = components.length;
        if (componentSize != bindings.length) {
            throw new IllegalArgumentException("Component count doesn't match archetype.");
        }

        try {
            for (int i = 0; i < componentSize; i++) {
                CleanComponent component = components[i];
                Preconditions.checkNotNull(component);

                ColumnBinding binding = binding(component.getClass());
                int index = binding.componentIndex;
                if (insertionValues[index] != null) {
                    throw new IllegalArgumentException("Duplicate component: " + component.getClass().getName() + ".");
                }

                binding.codec.validate(component);
                insertionValues[index] = component;
            }

            boolean reuse = !freeRows.isEmpty();
            int row = reuse ? freeRows.getInt(freeRows.size() - 1) : rowLimit;
            if (row >= currentSize) {
                resize(Math.addExact(currentSize, growStep));
            }

            for (int i = 0; i < bindings.length; i++) {
                ColumnBinding binding = bindings[i];

                binding.codec.write(insertionValues[i], binding, row);
            }

            entityRows.put(entityID, row);
            rowEntities.put(row, entityID);
            if (reuse) {
                freeRows.removeInt(freeRows.size() - 1);
            } else {
                rowLimit++;
            }
        } finally {
            Arrays.fill(insertionValues, null);
        }
    }

    @Override
    synchronized void removeEntity(int entityID) {
        requireStructuralAccess();

        int row = row(entityID);
        entityRows.remove(entityID);
        rowEntities.remove(row);
        if (row == rowLimit - 1) {
            rowLimit--;
            while (rowLimit > 0 && freeRows.rem(rowLimit - 1)) {
                rowLimit--;
            }

            int target = currentSize - shrinkStep;
            if (target >= initSize && target >= rowLimit) {
                resize(target);
            }
        } else {
            freeRows.add(row);
        }
    }

    private void resize(int size) {
        RowStorage.resizeAll(storage, size);

        currentSize = size;
    }

    @Override
    synchronized void beginExecution() {
        executions++;
    }

    @Override
    synchronized void endExecution() {
        if (executions == 0) {
            throw new IllegalStateException("No active pool execution.");
        }

        executions--;
    }

    private void requireStructuralAccess() {
        if (executions != 0) {
            throw new IllegalStateException("Structural changes aren't allowed while jobs use this pool.");
        }
    }

    private int row(int entityID) {
        int row = entityRows.get(entityID);
        if (row < 0) {
            throw new IllegalArgumentException("Unknown entity: " + entityID + ".");
        }

        return row;
    }

    private ColumnBinding binding(Class<?> component) {
        ColumnBinding binding = byClass.get(Preconditions.checkNotNull(component));
        if (binding == null) {
            throw new IllegalArgumentException("Component isn't stored in this archetype: " + component.getName() + ".");
        }

        return binding;
    }

    @Override
    @NonNull
    PrimitiveArray getArray(
            @NonNull Class<? extends @NonNull CleanComponent> component,
            @NonNull String @NonNull ... path) {

        ColumnBinding binding = binding(component);
        return binding.column(binding.layout.resolve(path));
    }

    @Override
    @NonNull
    PrimitiveArray getArray(
            @NonNull Class<? extends @NonNull CleanComponent> component,
            SchemaLayout.@NonNull Column column) {

        return binding(component).column(column);
    }

    @Override
    @NonNull
    PoolRows getRows() {
        PoolRows rows = new PoolRows(rowLimit);
        rows.limit = rowLimit;
        for (int row : freeRows) {
            rows.release(row);
        }

        return rows;
    }

    ArrayRange getArrayRange() {
        return new ArrayRange(0, rowLimit, new IntOpenHashSet(freeRows));
    }

    @Override
    int getEntityID(int index) {
        if (!rowEntities.containsKey(index)) {
            throw new IllegalStateException("No entity at \"index\"=" + index + ".");
        }

        return rowEntities.get(index);
    }

    @Override
    @NonNull
    String getSnapshot() {
        return PoolSnapshot.format(getClass().getSimpleName(), bindings, currentSize);
    }
}
