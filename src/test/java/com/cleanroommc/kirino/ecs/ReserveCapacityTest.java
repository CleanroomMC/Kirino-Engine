package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

class ReserveCapacityTest {

    private static CleanComponent[] payload(int value) {
        Value component = new Value();
        component.value = value;
        return new CleanComponent[]{component};
    }

    private static ComponentRegistry registry() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        fields.registerFieldType("int", int.class, new FieldDef(ScalarType.INT));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("value", Value.class, new MemberLayout("value"), "int");
        registry.lock();
        return registry;
    }

    public static class Value implements CleanComponent {

        public int value;
    }

    @Test
    void testBatchPreservesShrinkFloor() {
        EntityManager manager = new EntityManager(registry());
        CleanEntityHandle[] handles = new CleanEntityHandle[127];
        for (int i = 0; i < handles.length; i++) {
            handles[i] = manager.createEntity(payload(i));
        }

        manager.flush();
        ArchetypeDataPool pool = manager.startQuery(manager.newQuery().with(Value.class)).getFirst();
        assertEquals(handles.length, pool.getCurrentSize());
        for (CleanEntityHandle handle : handles) {
            assertTrue(handle.tryDestroy());
        }

        manager.flush();
        assertEquals(100, pool.getCurrentSize());
    }

    @Test
    void testBatchAppendsToExistingPool() {
        EntityManager manager = new EntityManager(registry());
        CleanEntityHandle first = manager.createEntity(payload(0));
        manager.flush();
        ArchetypeDataPool pool = manager.startQuery(manager.newQuery().with(Value.class)).getFirst();

        manager.createEntity(null, context -> assertEquals(257, pool.getCurrentSize()), payload(1));
        for (int i = 2; i <= 256; i++) {
            manager.createEntity(payload(i));
        }

        manager.flush();
        assertEquals(257, pool.getCurrentSize());
        assertEquals(0, first.readComponent(Value.class).orElseThrow().value);
        assertEquals(256, pool.getArray(Value.class, "value").getInt(256));
    }

    @Test
    void testBatchReusesHoles() {
        EntityManager manager = new EntityManager(registry());
        CleanEntityHandle[] handles = new CleanEntityHandle[100];
        for (int i = 0; i < handles.length; i++) {
            handles[i] = manager.createEntity(payload(i));
        }

        manager.flush();
        for (int i = 0; i < 40; i++) {
            assertTrue(handles[i].tryDestroy());
        }

        manager.flush();
        ArchetypeDataPool pool = manager.startQuery(manager.newQuery().with(Value.class)).getFirst();
        manager.createEntity(null, context -> assertEquals(180, pool.getCurrentSize()), payload(100));
        for (int i = 101; i < 220; i++) {
            manager.createEntity(payload(i));
        }

        manager.flush();
        assertEquals(180, pool.getRows().limit);
        assertEquals(180, pool.getCurrentSize());
        assertEquals(99, handles[99].readComponent(Value.class).orElseThrow().value);
    }

    @Test
    void testSmallAppendsKeepSpareCapacity() {
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry(), List.of(Value.class), 4);
        for (int i = 0; i < 4; i++) {
            pool.addEntity(i, payload(i));
        }

        pool.prepareInsertions(Integer.MAX_VALUE);
        assertEquals(4, pool.getCurrentSize());
        pool.prepareInsertions(1);
        assertEquals(6, pool.getCurrentSize());
        pool.addEntity(4, payload(4));
        pool.prepareInsertions(1);
        assertEquals(6, pool.getCurrentSize());
    }

    @Test
    void testBatchAfterReset() {
        EntityManager manager = new EntityManager(registry());
        manager.createEntity(payload(1));
        manager.flush();
        assertNull(manager.clearEntities(true));

        CleanEntityHandle handle = manager.createEntity(payload(2));
        manager.flush();
        assertEquals(2, handle.readComponent(Value.class).orElseThrow().value);
    }

    @Test
    void testBatchStopsAtNextCommand() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Value.class), 1);
        EntityManager manager = new EntityManager(registry, types -> pool);
        CleanEntityHandle first = manager.createEntity(payload(1));
        manager.createEntity(null, context -> assertEquals(2, pool.getCurrentSize()), payload(2));
        assertTrue(first.trySetComponent(payload(3)[0]));
        manager.createEntity(payload(4));
        manager.flush();
        assertEquals(3, pool.getRows().limit);
        assertEquals(3, first.readComponent(Value.class).orElseThrow().value);
        assertEquals(4, pool.getArray(Value.class, "value").getInt(2));
    }

    @Test
    void testBatchStopsAtNextArchetype() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Value.class), 1);
        EntityManager manager = new EntityManager(registry, types ->
                types.isEmpty() ? new HeapArrayArchetypePool(registry, types, 1) : pool);
        manager.createEntity(null, context -> assertEquals(2, pool.getCurrentSize()), payload(1));
        manager.createEntity(payload(2));
        manager.createEntity();
        manager.createEntity(payload(3));
        manager.flush();
        assertEquals(3, pool.getRows().limit);
    }

    @Test
    void testGrowingColumnsPreservesRows() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Value.class), 4);
        PrimitiveArray values = pool.getArray(Value.class, "value");
        pool.reserveCapacity(1024);
        assertEquals(1024, pool.getCurrentSize());
        assertEquals(0, pool.getRows().limit);
        assertSame(values, pool.getArray(Value.class, "value"));
        assertEquals(1024, values.length());
        assertTrue(pool.getRows().isOccupied(0) == false);
        pool.addEntity(7, payload(713));
        assertEquals(1, pool.getRows().limit);
        assertEquals(713, values.getInt(0));
        assertEquals(1024, pool.getCurrentSize());
    }

    @Test
    void testReservationNeverShrinks() {
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry(), List.of(Value.class), 4);
        pool.reserveCapacity(1024);
        pool.reserveCapacity(16);
        assertEquals(1024, pool.getCurrentSize());
        pool.trimCapacity();
        assertEquals(4, pool.getCurrentSize());
    }

    @Test
    void testPoolReservationChecks() {
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry(), List.of(Value.class), 4);
        assertThrows(IllegalArgumentException.class, () -> pool.reserveCapacity(-1));
        assertThrows(IllegalArgumentException.class, () -> pool.reserveCapacity(PoolCapacity.MAX_CAPACITY + 1));
        pool.beginExecution();
        assertThrows(IllegalStateException.class, () -> pool.reserveCapacity(1024));
        pool.endExecution();
        assertDoesNotThrow(() -> pool.reserveCapacity(1024));
    }

    @Test
    void testReservesBeforeFirstCommit() {
        EntityManager manager = new EntityManager(registry());
        manager.reserveCapacity(List.of(Value.class), 1024);
        assertEquals(1, manager.startQuery(manager.newQuery().with(Value.class)).size());
        var handle = manager.createEntity(payload(19));
        manager.flush();
        ArchetypeDataPool pool = manager.startQuery(manager.newQuery().with(Value.class)).getFirst();
        assertEquals(1024, pool.getCurrentSize());
        assertEquals(1, pool.getRows().limit);
        assertEquals(19, ((Value) pool.getComponent(handle.index, Value.class)).value);
    }

    @Test
    void testManagerReservationChecks() {
        EntityManager manager = new EntityManager(registry());
        assertThrows(IllegalArgumentException.class, () -> manager.reserveCapacity(List.of(Value.class, Value.class), 8));
        assertThrows(IllegalArgumentException.class, () -> manager.reserveCapacity(List.of(Value.class), -1));
        assertEquals(0, manager.startQuery(manager.newQuery().with(Value.class)).size());
        manager.lifecycle.finish(false);
        assertThrows(IllegalStateException.class, () -> manager.reserveCapacity(List.of(Value.class), 8));
    }

    @Test
    void testExecutionBlocksReservation() {
        EntityManager manager = new EntityManager(registry());
        EntityManager.ExecutionScope scope = manager.beginExecution(manager.newQuery());
        try {
            assertThrows(IllegalStateException.class,
                    () -> manager.reserveCapacity(List.of(Value.class), 1024));
            assertEquals(0, manager.startQuery(manager.newQuery().with(Value.class)).size());
        } finally {
            scope.close();
        }

        assertDoesNotThrow(() -> manager.reserveCapacity(List.of(Value.class), 1024));
    }

    @Test
    void testFailedReservationHidesPool() {
        AtomicBoolean factoryCalled = new AtomicBoolean();
        EntityManager manager = new EntityManager(registry(), components -> {
            factoryCalled.set(true);
            throw new IllegalStateException("pool factory failure");
        });
        assertThrows(IllegalStateException.class, () -> manager.reserveCapacity(List.of(Value.class), 1024));
        assertTrue(factoryCalled.get());
        assertEquals(0, manager.startQuery(manager.newQuery().with(Value.class)).size());
    }
}
