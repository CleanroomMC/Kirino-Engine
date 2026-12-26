package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.value.CanIgnoreReturnValue;
import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateCallback;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateContext;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityDestroyCallback;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityDestroyContext;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArrayType;
import com.cleanroommc.kirino.schemata.collections.ObjectArrayView;
import com.google.common.base.Preconditions;
import com.google.common.base.Throwables;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import org.jspecify.annotations.Nullable;

import java.lang.ref.SoftReference;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.function.Function;

/**
 * Owns entity slots, pending structural commands, and archetype storage.
 *
 * <p>The manager monitor serializes changes to slots, queues, archetype topology, and
 * execution admission. Projected composition tracks queued commands. Committed
 * composition identifies published data. Workers access stable storage while holding
 * an {@link ExecutionScope}.</p>
 */
final class EntityManager implements com.cleanroommc.kirino.ecs.api.EntityManager {

    private enum State {
        FREE,
        RESERVED,
        ALIVE,
        PENDING_DESTROY,
        RETIRED
    }

    private static final class Slot {

        /**
         * Identity version of this slot. Slots retire at the maximum generation.
         */
        private int generation;
        private State state = State.FREE;

        /**
         * Archetype storing the entity, or null before publication or after removal.
         */
        private @Nullable Archetype committed;

        /**
         * Composition after accepted commands, used to validate the next command.
         */
        private @Nullable Archetype projected;
        private @Nullable EntityCreateCallback createCallback;
        private @Nullable EntityDestroyCallback destroyCallback;

        private Archetype committed() {
            return Preconditions.checkNotNull(committed);
        }

        private Archetype projected() {
            return Preconditions.checkNotNull(projected);
        }
    }

    private static final class Archetype {

        private final ArchetypeKey key;
        private final ObjectArrayView<Class<? extends CleanComponent>> components;
        private @Nullable ArchetypeDataPool pool;

        @SuppressWarnings("unchecked")
        private Archetype(ArchetypeKey key, List<Class<? extends CleanComponent>> components) {
            this.key = key;
            this.components = ObjectArrayView.copyOf(components,
                    size -> (Class<? extends CleanComponent>[]) new Class<?>[size]);
        }

        private ArchetypeDataPool pool() {
            return Preconditions.checkNotNull(pool);
        }
    }

    private final ComponentRegistry componentRegistry;
    final RuntimeLifecycle lifecycle = new RuntimeLifecycle(this);
    private final @Nullable Function<List<Class<? extends CleanComponent>>, ArchetypeDataPool> poolFactory;
    private final Object2ObjectOpenHashMap<ArchetypeKey, @Nullable Archetype> archetypes =
            new Object2ObjectOpenHashMap<>();
    private final Object2ObjectOpenHashMap<ArchetypeKey, @Nullable SoftReference<HeapArrayArchetypePool.Storage>> recycled =
            new Object2ObjectOpenHashMap<>();
    private @Nullable Archetype lastCreateTarget;
    private @Nullable QueryCache queryCache;
    private int poolCount;

    /**
     * Commands in admission order, protected by the manager monitor.
     */
    private final ObjectArrayList<EntityCommand> commands = new ObjectArrayList<>();
    private final ReferenceOpenHashSet<ArchetypeDataPool> shrinkCandidates = new ReferenceOpenHashSet<>();
    private final IntArrayList freeSlots = new IntArrayList();
    private final CreateContext createContext = new CreateContext();
    private final DestroyContext destroyContext = new DestroyContext();
    private @Nullable Slot[] slots = new Slot[16];
    private int slotCount;

    /**
     * Count of admitted execution scopes that still protect storage.
     */
    private int executions;

    /**
     * Constructors and lifecycle callbacks run under the reentrant manager monitor.
     * They must not change the storage or session being accessed.
     */
    private boolean reentryBlocked;

    /**
     * Saved partial-commit or guard-release failure. Further work is rejected until cleanup.
     */
    private @Nullable Throwable failure;

    EntityManager(ComponentRegistry componentRegistry) {
        this.componentRegistry = Preconditions.checkNotNull(componentRegistry);
        poolFactory = null;
    }

    synchronized EntityManager newSessionManager() {
        requireAvailable();

        return new EntityManager(componentRegistry);
    }

    synchronized void reserveCapacity(List<Class<? extends CleanComponent>> components, int capacity) {
        requireAvailable();
        Preconditions.checkNotNull(components);

        PoolCapacity.validateRequested(capacity);
        Preconditions.checkState(executions == 0, "Cannot reserve capacity while jobs use this entity manager.");

        ArchetypeKey key = new ArchetypeKey(components);
        Archetype target = archetypes.get(key);
        if (target != null && target.pool != null) {
            target.pool.reserveCapacity(capacity);
            return;
        }

        List<Class<? extends CleanComponent>> poolComponents = target == null ? components : target.components;
        ArchetypeDataPool reserved = createPool(key, poolComponents, capacity);
        reserved.reserveCapacity(capacity);
        if (target == null) {
            target = new Archetype(key, components);
            archetypes.put(key, target);
        }

        target.pool = reserved;
        poolCount++;
        if (queryCache != null) {
            queryCache.clear();
        }
    }

    EntityManager(
            ComponentRegistry componentRegistry,
            Function<List<Class<? extends CleanComponent>>, ArchetypeDataPool> poolFactory) {

        this.componentRegistry = Preconditions.checkNotNull(componentRegistry);
        this.poolFactory = Preconditions.checkNotNull(poolFactory);
    }

    @Override
    public EntityQuery newQuery() {
        return EntityQuery.query();
    }

    final synchronized List<ArchetypeDataPool> startQuery(EntityQuery query) {
        requireAvailable();
        Preconditions.checkNotNull(query);

        List<ArchetypeDataPool> result = new ArrayList<>();
        var mustHave = QueryAccess.mustHave(query);
        var mustNotHave = QueryAccess.mustNotHave(query);
        for (Archetype archetype : archetypes.values()) {
            Preconditions.checkNotNull(archetype);
            if (archetype.pool == null) {
                continue;
            }

            boolean matches = true;
            for (Class<? extends CleanComponent> component : mustHave) {
                if (!archetype.key.contains(component)) {
                    matches = false;
                    break;
                }
            }

            if (!matches) {
                continue;
            }

            for (Class<? extends CleanComponent> component : mustNotHave) {
                if (archetype.key.contains(component)) {
                    matches = false;
                    break;
                }
            }

            if (matches) {
                result.add(archetype.pool);
            }
        }

        return result;
    }

    final synchronized ArchetypeDataPool[] selectPools(EntityQuery query) {
        requireAvailable();
        Preconditions.checkNotNull(query);

        if (poolCount < QueryCache.MIN_POOLS) {
            return startQuery(query).toArray(ArchetypeDataPool[]::new);
        }

        var required = QueryAccess.mustHave(query);
        var excluded = QueryAccess.mustNotHave(query);
        if ((long) required.size() + excluded.size() > QueryCache.MAX_CONDITIONS) {
            return startQuery(query).toArray(ArchetypeDataPool[]::new);
        }

        if (queryCache == null) {
            queryCache = new QueryCache();
        }

        int hash = QueryCache.hash(required, excluded);
        var cached = queryCache.find(hash, required, excluded);
        if (cached != null) {
            return cached;
        }

        ArchetypeDataPool[] pools = startQuery(query).toArray(ArchetypeDataPool[]::new);
        queryCache.store(hash, required, excluded, pools);
        return pools;
    }

    /**
     * Selects committed pools and acquires their guards under the manager monitor.
     *
     * <p>If acquisition fails, acquired guards are released in reverse order before
     * the cause is propagated.</p>
     *
     * @param query Composition filter owned by the launch
     * @return Scope retaining the selected pools until all accepted work ends
     * @throws IllegalStateException If the manager cannot admit work
     */
    final synchronized ExecutionScope beginExecution(EntityQuery query) {
        requireAvailable();

        ExecutionScope scope = new ExecutionScope(selectPools(query));
        int acquired = 0;
        try {
            for (ArchetypeDataPool pool : scope.pools) {
                pool.beginExecution();
                acquired++;
            }
        } catch (Throwable exception) {
            for (int i = acquired - 1; i >= 0; i--) {
                try {
                    scope.pools[i].endExecution();
                } catch (Throwable releaseFailure) {
                    failure = exception;
                    if (releaseFailure != exception) {
                        exception.addSuppressed(releaseFailure);
                    }
                }
            }

            Throwables.throwIfUnchecked(exception);
            throw new CompletionException(exception);
        }

        executions++;
        return scope;
    }

    void requireNoReentry() {
        Preconditions.checkState(!reentryBlocked,
                "Cannot reenter the entity manager from a lifecycle callback or component constructor.");
    }

    /**
     * Discards pending commands and committed rows after the runtime drain.
     *
     * <p>Attempts each remaining destroy callback once and clears the context on exit.
     * Reset expires old handles. Only detached allocations can be reused in the next epoch.</p>
     *
     * @param reset Whether to retain reusable slots and storage for the next epoch
     * @return The combined cleanup failure, or null on success
     * @throws IllegalStateException If an execution still protects storage
     */
    @Nullable
    synchronized Throwable clearEntities(boolean reset) {
        requireNoReentry();
        Preconditions.checkState(executions == 0, "Cannot clear entities while jobs use their storage.");

        reentryBlocked = true;
        Throwable cleanupFailure = null;
        try {
            commands.clear();
            discardStorage();
            freeSlots.clear();
            for (int i = 0; i < slotCount; i++) {
                Slot slot = slot(i);
                try {
                    if (slot.committed != null && slot.destroyCallback != null) {
                        destroyContext.entityID = i;
                        destroyContext.pool = slot.committed.pool;
                        slot.destroyCallback.beforeDestroy(destroyContext);
                    }
                } catch (Throwable callbackFailure) {
                    cleanupFailure = ExecutionFailures.merge(cleanupFailure, callbackFailure);
                } finally {
                    destroyContext.pool = null;
                    destroyContext.entityID = -1;
                    slot.committed = null;
                    slot.projected = null;
                    slot.createCallback = null;
                    slot.destroyCallback = null;
                    if (slot.generation == Integer.MAX_VALUE || slot.state == State.RETIRED) {
                        slot.state = State.RETIRED;
                    } else {
                        slot.generation++;
                        slot.state = State.FREE;
                        freeSlots.add(i);
                    }
                }
            }

            if (reset && cleanupFailure == null && failure == null && poolFactory == null) {
                for (Archetype archetype : archetypes.values()) {
                    Preconditions.checkNotNull(archetype);
                    if (archetype.pool instanceof HeapArrayArchetypePool heap && heap.currentSize > heap.initSize) {
                        recycled.put(archetype.key, new SoftReference<>(heap.detachStorage()));
                    }
                }
            }
        } catch (Throwable storageFailure) {
            cleanupFailure = ExecutionFailures.merge(cleanupFailure, storageFailure);
        } finally {
            commands.clear();
            commands.trim();
            shrinkCandidates.clear();
            shrinkCandidates.trim();
            lastCreateTarget = null;
            archetypes.clear();
            archetypes.trim();
            if (queryCache != null) {
                queryCache.clear();
            }

            queryCache = null;
            poolCount = 0;
            createContext.components = null;
            destroyContext.pool = null;
            destroyContext.entityID = -1;
            failure = null;
            if (!reset) {
                slots = new Slot[16];
                slotCount = 0;
                freeSlots.clear();
                freeSlots.trim();
            }

            reentryBlocked = false;
        }

        return cleanupFailure;
    }

    synchronized void discardStorage() {
        recycled.clear();
        recycled.trim();
    }

    /**
     * Protects selected pools and their command writer until actual execution completes.
     */
    final class ExecutionScope implements AutoCloseable {

        private final ArchetypeDataPool[] pools;
        private final EntityCommands commandWriter = new ExecutionCommands(this);
        private boolean closed;

        private ExecutionScope(ArchetypeDataPool[] pools) {
            this.pools = pools;
        }

        /**
         * Returns the pools selected at admission.
         *
         * @return The scope-owned array, readable only while the scope is open
         */
        ArchetypeDataPool[] pools() {
            return pools;
        }

        /**
         * Returns the writer bound to this execution.
         *
         * @return The command writer valid while this scope is open
         */
        EntityCommands commands() {
            return commandWriter;
        }

        /**
         * Releases all pool guards once under the manager monitor.
         *
         * <p>A release failure poisons the manager after the other releases have been attempted.</p>
         */
        @Override
        public void close() {
            synchronized (EntityManager.this) {
                if (closed) {
                    return;
                }

                closed = true;
                Throwable releaseFailure = null;
                for (int i = pools.length - 1; i >= 0; i--) {
                    try {
                        pools[i].endExecution();
                    } catch (Throwable exception) {
                        if (releaseFailure == null) {
                            releaseFailure = exception;
                        } else if (releaseFailure != exception) {
                            releaseFailure.addSuppressed(exception);
                        }
                    }
                }

                executions--;
                if (releaseFailure != null) {
                    failure = releaseFailure;
                    Throwables.throwIfUnchecked(releaseFailure);
                    throw new CompletionException(releaseFailure);
                }
            }
        }
    }

    private final class ExecutionCommands implements EntityCommands {

        private final ExecutionScope execution;

        private ExecutionCommands(ExecutionScope execution) {
            this.execution = execution;
        }

        @CanIgnoreReturnValue
        @Override
        public CleanEntityHandle createEntity(CleanComponent... components) {
            return createEntity(null, null, components);
        }

        @CanIgnoreReturnValue
        @Override
        public CleanEntityHandle createEntity(
                @Nullable EntityDestroyCallback destroyCallback,
                @Nullable EntityCreateCallback createCallback,
                CleanComponent... components) {

            synchronized (EntityManager.this) {
                requireOpen();
                return createEntityInternal(destroyCallback, createCallback, components);
            }
        }

        @Override
        public boolean tryDestroy(int entityID) {
            synchronized (EntityManager.this) {
                Slot slot = target(entityID);
                if (slot == null) {
                    return false;
                }

                enqueueDestroy(entityID, slot);
                return true;
            }
        }

        @Override
        public boolean trySetComponent(int entityID, CleanComponent component) {
            synchronized (EntityManager.this) {
                Slot slot = target(entityID);
                return slot != null && enqueueSetComponent(entityID, slot, component);
            }
        }

        @Override
        public boolean tryAddComponent(int entityID, CleanComponent component) {
            synchronized (EntityManager.this) {
                Slot slot = target(entityID);
                return slot != null && enqueueAddComponent(entityID, slot, component);
            }
        }

        @Override
        public boolean tryRemoveComponent(int entityID, Class<? extends CleanComponent> component) {
            synchronized (EntityManager.this) {
                Slot slot = target(entityID);
                return slot != null && enqueueRemoveComponent(entityID, slot, component);
            }
        }

        @Nullable
        private Slot target(int entityID) {
            requireOpen();
            if (entityID < 0 || entityID >= slotCount) {
                return null;
            }

            Slot slot = slot(entityID);
            if (slot.state != State.ALIVE || slot.committed == null) {
                return null;
            }

            for (ArchetypeDataPool pool : execution.pools) {
                if (slot.committed.pool == pool) {
                    return slot;
                }
            }

            return null;
        }

        private void requireOpen() {
            requireHealthy();

            Preconditions.checkState(!execution.closed, "The entity command writer's execution has ended.");
        }
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public synchronized void flush() {
        requireAvailable();
        Preconditions.checkState(executions == 0, "Cannot flush while jobs use this entity manager.");

        int size = commands.size();

        if (size == 0) {
            return;
        }

        reentryBlocked = true;
        try {
            Object[] objElements = commands.elements();
            boolean validationIntact = true;
            Archetype createTarget = null;
            int preparedUntil = 0;
            for (int i = 0; i < size; i++) {
                EntityCommand command = (EntityCommand) objElements[i];
                Slot slot = slot(command.index());

                Preconditions.checkState(
                        slot.generation == command.generation()
                                && slot.state != State.FREE
                                && slot.state != State.RETIRED,
                        "Expired entity command at \"index\"=%s.", command.index());

                switch (command.type()) {
                    case CREATE -> {
                        if (createTarget == null || i >= preparedUntil) {
                            ArchetypeKey key = Preconditions.checkNotNull(command.target());
                            createTarget = Preconditions.checkNotNull(archetypes.get(key));
                            int count = consecutiveCreates(i, key);
                            pool(createTarget, count).prepareInsertions(count);
                            preparedUntil = i + count;
                        }

                        validationIntact = create(slot, command, createTarget, validationIntact);
                    }
                    case DESTROY -> {
                        validationIntact &= slot.destroyCallback == null;
                        destroy(slot, command.index());
                    }
                    case SET_COM -> slot.committed().pool().setComponent(command.index(),
                            Preconditions.checkNotNull(command.component()));
                    case ADD_COM, REMOVE_COM -> migrate(slot, command);
                }
            }

            if (!shrinkCandidates.isEmpty()) {
                for (ArchetypeDataPool pool : shrinkCandidates) {
                    pool.trimCapacity();
                }
            }
        } catch (Throwable exception) {
            failure = exception;
            Throwables.throwIfUnchecked(exception);
            throw new CompletionException(exception);
        } finally {
            commands.clear();
            shrinkCandidates.clear();
            createContext.components = null;
            destroyContext.pool = null;
            destroyContext.entityID = -1;
            reentryBlocked = false;
        }
    }

    private int consecutiveCreates(int start, ArchetypeKey target) {
        int end = start + 1;
        while (end < commands.size()) {
            EntityCommand next = commands.get(end);
            if (next.type() != EntityCommand.Type.CREATE || next.target() != target) {
                break;
            }

            end++;
        }

        return end - start;
    }

    /**
     * Invokes the <code>CREATE</code> callback before publication of the committed values.
     *
     * @param slot Reserved slot owned by this command
     * @param command <code>CREATE</code> command with validated component classes and borrowed payloads
     * @param target Archetype prepared for this run of consecutive creations
     * @param validationIntact Whether earlier callbacks preserved all borrowed references
     * @return Whether later commands may still rely on admission validation
     */
    private boolean create(Slot slot, EntityCommand command, Archetype target, boolean validationIntact) {
        ArchetypeDataPool pool = target.pool();
        CleanComponent[] components = Preconditions.checkNotNull(command.components()).elements();
        if (slot.createCallback != null) {
            createContext.components = components;
            try {
                if (validationIntact && slot.createCallback instanceof EntityCreateCallback.ValidationAware callback) {
                    validationIntact = callback.prepareForCommit(createContext);
                } else {
                    slot.createCallback.beforeCreate(createContext);
                    validationIntact = false;
                }
            } finally {
                createContext.components = null;
            }
        }

        if (validationIntact) {
            pool.addValidatedEntity(command.index(), components);
        } else {
            pool.addEntity(command.index(), components);
        }

        slot.committed = target;
        if (slot.state == State.RESERVED) {
            slot.state = State.ALIVE;
        }

        slot.createCallback = null;
        return validationIntact;
    }

    /**
     * Invokes the remaining destroy callback once, removes the row, and advances the generation.
     *
     * @param slot Slot owning the committed row
     * @param index Entity ID in the slot table
     */
    private void destroy(Slot slot, int index) {
        ArchetypeDataPool source = slot.committed().pool();
        if (slot.destroyCallback != null) {
            EntityDestroyCallback callback = slot.destroyCallback;
            slot.destroyCallback = null;
            destroyContext.entityID = index;
            destroyContext.pool = source;
            try {
                callback.beforeDestroy(destroyContext);
            } finally {
                destroyContext.pool = null;
                destroyContext.entityID = -1;
            }
        }

        source.removeEntity(index);
        shrinkCandidates.add(source);
        slot.committed = null;
        slot.projected = null;
        slot.createCallback = null;
        slot.destroyCallback = null;
        if (slot.generation == Integer.MAX_VALUE) {
            slot.state = State.RETIRED;
        } else {
            slot.generation++;
            slot.state = State.FREE;
            freeSlots.add(index);
        }
    }

    /**
     * Copies shared columns into the target archetype before removing the source row.
     *
     * @param slot Slot with a committed source archetype
     * @param command Accepted ADD or REMOVE specifying the target
     */
    private void migrate(Slot slot, EntityCommand command) {
        ArchetypeDataPool source = slot.committed().pool();
        Archetype target = Preconditions.checkNotNull(archetypes.get(command.target()));
        pool(target, 1).addEntityFrom(command.index(), source,
                command.type() == EntityCommand.Type.ADD_COM ? command.component() : null);
        source.removeEntity(command.index());
        shrinkCandidates.add(source);
        slot.committed = target;
    }

    @CanIgnoreReturnValue
    @Override
    public CleanEntityHandle createEntity(CleanComponent... components) {
        return createEntity(null, null, components);
    }

    @CanIgnoreReturnValue
    @Override
    public synchronized CleanEntityHandle createEntity(
            @Nullable EntityDestroyCallback destroyCallback,
            @Nullable EntityCreateCallback createCallback,
            CleanComponent... components) {

        requireAvailable();

        return createEntityInternal(destroyCallback, createCallback, components);
    }

    /**
     * Validates and reserves a slot while holding the manager monitor.
     *
     * <p>The caller has checked manager health and has normal admission or an open scope.</p>
     *
     * @param destroyCallback Optional callback for removal of committed data
     * @param createCallback Optional callback that prepares the payload during commit
     * @param components Registered payload values with distinct component classes
     * @return A handle for the reserved generation
     */
    private CleanEntityHandle createEntityInternal(
            @Nullable EntityDestroyCallback destroyCallback,
            @Nullable EntityCreateCallback createCallback,
            CleanComponent[] components) {

        Preconditions.checkNotNull(components);

        ObjectArrayView<CleanComponent> values = ObjectArrayView.copyOf(components);
        Archetype target = creationTarget(values);
        int index;
        Slot slot;
        if (freeSlots.isEmpty()) {
            index = slotCount;
            if (index == slots.length) {
                slots = Arrays.copyOf(slots, Math.multiplyExact(slots.length, 2));
            }

            slot = new Slot();
        } else {
            index = freeSlots.getInt(freeSlots.size() - 1);
            slot = slot(index);
        }

        CleanEntityHandle handle = new CleanEntityHandle(this, index, slot.generation);
        commands.add(new EntityCommand(index, slot.generation, EntityCommand.Type.CREATE,
                values, null, null, target.key));
        if (index == slotCount) {
            slots[slotCount++] = slot;
        } else {
            freeSlots.removeInt(freeSlots.size() - 1);
        }

        slot.state = State.RESERVED;
        slot.projected = target;
        slot.createCallback = createCallback;
        slot.destroyCallback = destroyCallback;
        return handle;
    }

    synchronized boolean tryDestroy(int index, int generation) {
        requireAvailable();

        Slot slot = slot(index);
        if (!acceptsCommands(slot, generation)) {
            return false;
        }

        enqueueDestroy(index, slot);
        return true;
    }

    private void enqueueDestroy(int index, Slot slot) {
        commands.add(new EntityCommand(index, slot.generation, EntityCommand.Type.DESTROY,
                null, null, null, null));
        slot.state = State.PENDING_DESTROY;
    }

    synchronized boolean trySetComponent(int index, int generation, CleanComponent component) {
        requireAvailable();

        Slot slot = slot(index);
        if (!acceptsCommands(slot, generation)) {
            return false;
        }

        return enqueueSetComponent(index, slot, component);
    }

    private boolean enqueueSetComponent(int index, Slot slot, CleanComponent component) {
        Preconditions.checkNotNull(component);

        if (!slot.projected().key.contains(component.getClass())) {
            return false;
        }

        validate(component);
        commands.add(new EntityCommand(index, slot.generation, EntityCommand.Type.SET_COM,
                null, component, component.getClass(), null));
        return true;
    }

    synchronized boolean tryAddComponent(int index, int generation, CleanComponent component) {
        requireAvailable();

        Slot slot = slot(index);
        if (!acceptsCommands(slot, generation)) {
            return false;
        }

        return enqueueAddComponent(index, slot, component);
    }

    private boolean enqueueAddComponent(int index, Slot slot, CleanComponent component) {
        Preconditions.checkNotNull(component);

        Archetype projected = slot.projected();
        if (projected.key.contains(component.getClass())) {
            return false;
        }

        validate(component);
        List<Class<? extends CleanComponent>> types = new ReferenceArrayList<>(projected.components);
        types.add(component.getClass());
        Archetype target = archetype(types);
        commands.add(new EntityCommand(index, slot.generation, EntityCommand.Type.ADD_COM,
                null, component, component.getClass(), target.key));
        slot.projected = target;
        return true;
    }

    synchronized boolean tryRemoveComponent(int index, int generation, Class<? extends CleanComponent> component) {
        requireAvailable();

        Slot slot = slot(index);
        if (!acceptsCommands(slot, generation)) {
            return false;
        }

        return enqueueRemoveComponent(index, slot, component);
    }

    private boolean enqueueRemoveComponent(int index, Slot slot, Class<? extends CleanComponent> component) {
        Preconditions.checkNotNull(component);

        Archetype projected = slot.projected();
        if (!projected.key.contains(component)) {
            return false;
        }

        List<Class<? extends CleanComponent>> types = new ReferenceArrayList<>(projected.components);
        types.removeIf(type -> type == component);
        Archetype target = archetype(types);
        commands.add(new EntityCommand(index, slot.generation, EntityCommand.Type.REMOVE_COM,
                null, null, component, target.key));
        slot.projected = target;
        return true;
    }

    synchronized boolean isValid(int index, int generation) {
        return lifecycle.state() == CleanECSRuntime.State.RUNNING
                && failure == null && index >= 0 && index < slotCount && acceptsCommands(slot(index), generation);
    }

    synchronized boolean contains(int index, int generation, Class<? extends CleanComponent> component) {
        requireAvailable();
        Preconditions.checkNotNull(component);

        return isValid(index, generation) && slot(index).projected().key.contains(component);
    }

    synchronized <T extends CleanComponent> Optional<T> readComponent(int index, int generation, Class<T> component) {
        requireAvailable();
        Preconditions.checkNotNull(component);
        Preconditions.checkState(executions == 0,
                "Cannot read component copies while jobs use this entity manager.");

        if (!isAlive(index, generation)) {
            return Optional.empty();
        }

        Archetype committed = slot(index).committed();
        if (!committed.key.contains(component)) {
            return Optional.empty();
        }

        reentryBlocked = true;
        try {
            return Optional.of(component.cast(committed.pool().getComponent(index, component)));
        } finally {
            reentryBlocked = false;
        }
    }

    synchronized boolean isAlive(int index, int generation) {
        if (lifecycle.state() != CleanECSRuntime.State.RUNNING || failure != null || index < 0 || index >= slotCount) {
            return false;
        }

        Slot slot = slot(index);
        return slot.generation == generation && slot.state == State.ALIVE;
    }

    synchronized int getLatestGeneration(int entityID) {
        return slot(entityID).generation;
    }

    synchronized List<Class<? extends CleanComponent>> getComponentTypes(int entityID) {
        Slot slot = slot(entityID);
        return slot.projected == null ? List.of() : slot.projected.components;
    }

    private ArchetypeDataPool createPool(
            ArchetypeKey key,
            List<Class<? extends CleanComponent>> components,
            int requested) {

        if (poolFactory != null) {
            return Preconditions.checkNotNull(poolFactory.apply(components));
        }

        SoftReference<HeapArrayArchetypePool.Storage> reference = recycled.remove(key);
        HeapArrayArchetypePool.Storage storage = reference == null ? null : reference.get();
        if (storage != null && (requested > storage.capacity() || requested <= storage.capacity() / 4)) {
            storage = null;
        }

        return new HeapArrayArchetypePool(componentRegistry, components, 100, storage);
    }

    private ArchetypeDataPool pool(Archetype archetype, int requested) {
        if (archetype.pool == null) {
            archetype.pool = createPool(archetype.key, archetype.components, requested);
            poolCount++;
            if (queryCache != null) {
                queryCache.clear();
            }
        }

        return archetype.pool;
    }

    private Archetype creationTarget(ObjectArrayView<CleanComponent> values) {
        Archetype previous = lastCreateTarget;
        if (previous != null && previous.components.size() != values.size()) {
            previous = null;
        }

        for (int i = 0; i < values.size(); i++) {
            CleanComponent value = values.get(i);
            validate(value);
            if (previous != null && previous.components.get(i) != value.getClass()) {
                previous = null;
            }
        }

        if (previous != null) {
            return previous;
        }

        List<Class<? extends CleanComponent>> types = new ReferenceArrayList<>(values.size());
        for (CleanComponent value : values.elements()) {
            types.add(value.getClass());
        }

        lastCreateTarget = archetype(types);
        return lastCreateTarget;
    }

    private Archetype archetype(List<Class<? extends CleanComponent>> components) {
        ArchetypeKey key = new ArchetypeKey(components);
        Archetype archetype = archetypes.get(key);
        if (archetype == null) {
            archetype = new Archetype(key, components);
            archetypes.put(key, archetype);
        }

        return archetype;
    }

    private void validate(CleanComponent component) {
        Preconditions.checkNotNull(component);

        componentRegistry.getCodec(component.getClass()).validate(component);
    }

    private Slot slot(int index) {
        Objects.checkIndex(index, slotCount);

        return Preconditions.checkNotNull(slots[index]);
    }

    private static boolean acceptsCommands(Slot slot, int generation) {
        return slot.generation == generation && (slot.state == State.RESERVED || slot.state == State.ALIVE);
    }

    private static final class CreateContext implements EntityCreateContext {

        private CleanComponent @Nullable [] components;

        @Override
        public <T extends CleanComponent> T getComponent(Class<T> component) {
            Preconditions.checkState(components != null, "The entity create context is no longer active.");
            Preconditions.checkNotNull(component);

            for (CleanComponent value : components) {
                if (value.getClass() == component) {
                    return component.cast(value);
                }
            }

            throw new IllegalArgumentException("The entity does not contain component " + component.getName() + ".");
        }
    }

    private static final class DestroyContext implements EntityDestroyContext {

        private int entityID = -1;
        private @Nullable ArchetypeDataPool pool;

        @Override
        public <T extends CleanComponent> T getComponent(Class<T> component) {
            ArchetypeDataPool pool = activePool();
            Preconditions.checkNotNull(component);

            if (!pool.components.contains(component)) {
                throw new IllegalArgumentException("The entity does not contain component " + component.getName() + ".");
            }

            return component.cast(pool.getComponent(entityID, component));
        }

        @Override
        public byte getByte(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.BYTE).getByte(pool.getEntityRow(entityID));
        }

        @Override
        public short getShort(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.SHORT).getShort(pool.getEntityRow(entityID));
        }

        @Override
        public int getInt(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.INT).getInt(pool.getEntityRow(entityID));
        }

        @Override
        public long getLong(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.LONG).getLong(pool.getEntityRow(entityID));
        }

        @Override
        public float getFloat(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.FLOAT).getFloat(pool.getEntityRow(entityID));
        }

        @Override
        public double getDouble(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.DOUBLE).getDouble(pool.getEntityRow(entityID));
        }

        @Override
        public boolean getBool(Class<? extends CleanComponent> component, String... path) {
            ArchetypeDataPool pool = activePool();
            return field(pool, component, path, PrimitiveArrayType.BOOL).getBool(pool.getEntityRow(entityID));
        }

        private static PrimitiveArray field(
                ArchetypeDataPool pool,
                Class<? extends CleanComponent> component,
                String[] path,
                PrimitiveArrayType expected) {

            PrimitiveArray array = pool.getArray(component, path);
            Preconditions.checkArgument(array.type() == expected, "The field has a different primitive type.");

            return array;
        }

        private ArchetypeDataPool activePool() {
            Preconditions.checkState(pool != null, "The entity destroy context is no longer active.");

            return pool;
        }
    }

    private void requireAvailable() {
        lifecycle.requireRunning();
        requireHealthy();
    }

    private void requireHealthy() {
        if (failure != null) {
            throw new IllegalStateException("Entity manager failed during commit or execution release.", failure);
        }

        requireNoReentry();
    }
}
