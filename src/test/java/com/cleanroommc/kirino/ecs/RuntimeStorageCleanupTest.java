package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RuntimeStorageCleanupTest {

    private static class Value implements CleanComponent {

        @Packed
        private int id;
        private int count;
    }

    private static class Flag implements CleanComponent {

        private boolean enabled;
    }

    private static EntityManager manager() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        fields.registerFieldType("int", int.class, new FieldDef(ScalarType.INT));
        fields.registerFieldType("bool", boolean.class, new FieldDef(ScalarType.BOOL));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("value", Value.class, new MemberLayout("id", "count"), "int", "int");
        registry.registerComponent("flag", Flag.class, new MemberLayout("enabled"), "bool");
        registry.lock();
        return new EntityManager(registry);
    }

    private static Object field(Object target, String name) throws Exception {
        var field = ReflectionUtils.getFieldHandleByNameIncludingSuperclasses(target.getClass(), name);
        return field.get(target);
    }

    @Test
    void testResetRebindsStorage() throws Exception {
        EntityManager manager = manager();
        manager.reserveCapacity(List.of(Value.class, Flag.class), 256);
        Value value = new Value();
        value.id = 11;
        value.count = 19;
        Flag flag = new Flag();
        flag.enabled = true;
        List<Integer> destroyed = new ArrayList<>();
        CleanEntityHandle handle = manager.createEntity(context -> {
            destroyed.add(context.getInt(Value.class, "id"));
            destroyed.add(context.getInt(Value.class, "count"));
        }, null, value, flag);
        manager.flush();
        var old = manager.startQuery(manager.newQuery()).getFirst();
        var packed = old.getArray(Value.class, "id");
        var plain = old.getArray(Value.class, "count");
        var buffer = ((HeapByteBufferPackedPool) field(packed, "pool")).buffer();
        Object array = field(plain, "intArray");

        manager.lifecycle.finish(true);
        assertEquals(List.of(11, 19), destroyed);
        assertFalse(handle.isAlive());
        assertTrue(manager.startQuery(manager.newQuery()).isEmpty());
        assertEquals(0, packed.length());
        assertEquals(0, plain.length());

        manager.reserveCapacity(List.of(Flag.class, Value.class), 256);
        manager.createEntity(new Flag(), new Value());
        manager.flush();
        var current = manager.startQuery(manager.newQuery()).getFirst();
        var id = current.getArray(Value.class, "id");
        var count = current.getArray(Value.class, "count");
        assertNotSame(old, current);
        assertSame(buffer, ((HeapByteBufferPackedPool) field(id, "pool")).buffer());
        assertSame(array, field(count, "intArray"));
        assertThrows(IndexOutOfBoundsException.class, () -> packed.setInt(0, 77));
        assertThrows(IndexOutOfBoundsException.class, () -> plain.setInt(0, 77));
        assertEquals(0, id.getInt(0));
        assertEquals(0, count.getInt(0));
        assertFalse(current.getArray(Flag.class, "enabled").getBool(0));
        assertFalse(handle.tryDestroy());
    }

    @Test
    void testResetDropsUnusedStorage() throws Exception {
        EntityManager manager = manager();
        manager.reserveCapacity(List.of(Value.class), 1024);
        manager.lifecycle.finish(true);
        manager.createEntity(new Value());
        manager.flush();
        var pool = manager.startQuery(manager.newQuery()).getFirst();
        assertEquals(pool.initSize, pool.currentSize);

        manager.reserveCapacity(List.of(Value.class), 1024);
        manager.lifecycle.finish(true);
        manager.lifecycle.finish(true);
        assertTrue(((Map<?, ?>) field(manager, "recycled")).isEmpty());
    }

    @Test
    void testFailedCommitDropsStorage() throws Exception {
        EntityManager manager = manager();
        manager.reserveCapacity(List.of(Value.class), 256);
        List<Integer> destroyed = new ArrayList<>();
        manager.createEntity(context -> destroyed.add(context.getInt(Value.class, "id")), null, new Value());
        var failure = new IllegalStateException();
        manager.createEntity(context -> fail("Uncommitted row"), context -> {
            throw failure;
        }, new Value());
        assertSame(failure, assertThrows(IllegalStateException.class, manager::flush));
        manager.lifecycle.finish(true);
        assertEquals(List.of(0), destroyed);
        assertTrue(((Map<?, ?>) field(manager, "recycled")).isEmpty());
    }

    @Test
    void testStorageStaysLocal() throws Exception {
        EntityManager manager = manager();
        manager.reserveCapacity(List.of(Value.class), 256);
        manager.lifecycle.finish(true);
        EntityManager other = manager.newSessionManager();
        assertTrue(((Map<?, ?>) field(other, "recycled")).isEmpty());
        assertEquals(1, ((Map<?, ?>) field(manager, "recycled")).size());
        manager.lifecycle.finish(false);
        assertTrue(((Map<?, ?>) field(manager, "recycled")).isEmpty());
    }

    @Test
    void testFailedResetDropsStorage() throws Exception {
        EntityManager manager = manager();
        manager.reserveCapacity(List.of(Value.class), 256);
        var failure = new IllegalStateException();
        manager.lifecycle.setClearScratch(() -> {
            throw failure;
        });
        assertSame(failure, assertThrows(IllegalStateException.class, () -> manager.lifecycle.finish(true)));
        assertEquals(CleanECSRuntime.State.CLOSED, manager.lifecycle.state());
        assertTrue(((Map<?, ?>) field(manager, "recycled")).isEmpty());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void testCleanupReleasesStorageAndCaches(boolean reset) throws Exception {
        CleanComponent[] markers = {new QueryCacheTest.M0(), new QueryCacheTest.M1(), new QueryCacheTest.M2(),
                new QueryCacheTest.M3(), new QueryCacheTest.M4(), new QueryCacheTest.M5(), new QueryCacheTest.M6()};
        ComponentRegistry registry = new ComponentRegistry(new FieldRegistry(new StructRegistry()));
        for (int i = 0; i < markers.length; i++) {
            registry.registerComponent("m" + i, markers[i].getClass(), new MemberLayout());
        }

        registry.lock();
        EntityManager manager = new EntityManager(registry);
        for (int mask = 0; mask < 64; mask++) {
            List<CleanComponent> values = new ArrayList<>();
            values.add(markers[0]);
            for (int bit = 0; bit < 6; bit++) {
                if ((mask & (1 << bit)) != 0) {
                    values.add(markers[bit + 1]);
                }
            }

            manager.createEntity(context -> {
            }, null, values.toArray(CleanComponent[]::new));
        }

        manager.flush();
        assertEquals(64, manager.selectPools(EntityQuery.query()).length);
        assertNotNull(field(manager, "queryCache"));
        manager.createEntity(context -> fail("Uncommitted destroy callback must not run"),
                context -> fail("Uncommitted create callback must not run"), markers[0]);
        Object[] slots = (Object[]) field(manager, "slots");
        JobExecutor executor = new JobExecutor(new JobRegistry(registry), manager);
        JobWorkloadCache cache = (JobWorkloadCache) field(executor, "workloads");
        JobWorkload retained = cache.acquire();
        retained.estimates = new int[128];
        cache.release(retained);

        manager.lifecycle.finish(reset);

        assertNull(field(manager, "queryCache"));
        assertTrue(((Map<?, ?>) field(manager, "archetypes")).isEmpty());
        assertTrue(((List<?>) field(manager, "commands")).isEmpty());
        for (Object slot : slots) {
            if (slot != null) {
                assertNull(field(slot, "committed"));
                assertNull(field(slot, "projected"));
                assertNull(field(slot, "createCallback"));
                assertNull(field(slot, "destroyCallback"));
            }
        }

        JobWorkload replacement = cache.acquire();
        assertNotSame(retained, replacement);
        assertEquals(0, replacement.estimates.length);
        if (reset) {
            assertEquals(0, manager.selectPools(EntityQuery.query()).length);
        } else {
            assertThrows(IllegalStateException.class, () -> manager.selectPools(EntityQuery.query()));
        }
    }

    @Test
    void testEpochExhaustionClosesRuntime() throws Exception {
        EntityManager manager = new EntityManager(new ComponentRegistry(new FieldRegistry(new StructRegistry())));
        var epoch = ReflectionUtils.getFieldHandleByNameIncludingSuperclasses(RuntimeLifecycle.class, "epoch");
        epoch.set(manager.lifecycle, Long.MAX_VALUE);
        assertThrows(IllegalStateException.class, () -> manager.lifecycle.finish(true));
        assertEquals(CleanECSRuntime.State.CLOSED, manager.lifecycle.state());
    }
}
