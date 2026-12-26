package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.config.KirinoConfig;
import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import net.minecraft.launchwrapper.Launch;
import net.minecraftforge.fml.relauncher.FMLInjectionData;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EcsValidationTest {

    @TempDir
    Path temporaryDirectory;
    private static final String LONG_FIELD = "field".repeat(30);

    private static ComponentRegistry emptyComponentRegistry() {
        ComponentRegistry registry = new ComponentRegistry(new FieldRegistry(new StructRegistry()));
        registry.registerComponent("missing", MissingComponent.class, new MemberLayout());
        registry.lock();
        return registry;
    }

    public static class Leaf {

        public int value;
    }

    public static class Nested {

        public @Nullable Leaf leaf;
    }

    public static class TestComponent implements CleanComponent {

        public int id;
        public @Nullable Vector3f position;
        public @Nullable Leaf leaf;
    }

    public static class MissingComponent implements CleanComponent {
    }

    public static class TestJob implements ParallelJob {

        @Override
        public void execute(@NonNull EntityCommands entities, int index, int entityID, int ordinal) {
            assertEquals(0, entityID);
        }

        @Override
        public void query(@NonNull EntityQuery query) {
        }

        @Override
        public int estimateWorkload(int index) {
            return 1;
        }
    }

    public static class InvalidJob extends TestJob {

        @Override
        public int estimateWorkload(int index) {
            return 0;
        }
    }

    public static class ExternalJob extends TestJob {

        @JobExternalDataQuery
        private Object required;
    }

    @Test
    void testFieldPathResolution() {
        StructRegistry structs = new StructRegistry();
        structs.registerStructType("leaf", Leaf.class, new MemberLayout(LONG_FIELD),
                new StructDef(new FieldDef(ScalarType.INT)));
        structs.registerStructType("nested", Nested.class, new MemberLayout("leaf"),
                new StructDef(new FieldDef("leaf")));
        assertEquals(0, structs.getFieldOrdinal("nested", "leaf", LONG_FIELD));
        assertThrows(IllegalArgumentException.class, () -> structs.getFieldOrdinal("nested"));
        var error = assertThrows(IllegalArgumentException.class,
                () -> structs.getFieldOrdinal("leaf", LONG_FIELD + "missing"));
        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains(LONG_FIELD + "missing"));
        assertThrows(NullPointerException.class, () -> structs.getFieldOrdinal("nested", new String[]{null}));

        FieldRegistry fields = new FieldRegistry(structs);
        fields.registerFieldType("integer", int.class, new FieldDef(ScalarType.INT));
        fields.registerFieldType("vector", Vector3f.class, new FieldDef(ScalarType.VEC3));
        fields.registerFieldType("leafField", Leaf.class, new FieldDef("leaf"));
        ComponentRegistry components = new ComponentRegistry(fields);
        components.registerComponent("test", TestComponent.class, new MemberLayout("id", "position", "leaf"),
                "integer", "vector", "leafField");
        assertEquals(0, components.getFieldOrdinal("test", "id"));
        assertEquals(3, components.getFieldOrdinal("test", "position", "z"));
        assertEquals(4, components.getFieldOrdinal("test", "leaf", LONG_FIELD));
        assertThrows(IllegalArgumentException.class, () -> components.getFieldOrdinal("test"));
        assertThrows(IllegalArgumentException.class, () -> components.getFieldOrdinal("missing", "id"));
        assertThrows(IllegalArgumentException.class, () -> components.getFieldOrdinal("test", "absent"));
        assertThrows(IllegalArgumentException.class, () -> components.getFieldOrdinal("test", "id", "x"));
        assertThrows(IllegalArgumentException.class, () -> components.getFieldOrdinal("test", "position", "invalid"));
    }

    @Test
    void testComponentAndFieldConversions() {
        StructRegistry structs = new StructRegistry();
        FieldRegistry fields = new FieldRegistry(structs);
        fields.registerFieldType("integer", int.class, new FieldDef(ScalarType.INT));
        fields.registerFieldType("vector", Vector3f.class, new FieldDef(ScalarType.VEC3));
        ComponentRegistry components = new ComponentRegistry(fields);
        components.registerComponent("test", TestComponent.class, new MemberLayout("id", "position"), "integer", "vector");
        fields.lock();
        components.lock();
        Object[] values = {9, 1.5f, -2f, 3.25f};
        CleanComponent component = components.newComponent("test", values);
        assertInstanceOf(TestComponent.class, component);
        assertArrayEquals(values, components.flattenComponent(component));
        assertEquals(42, fields.newField("integer", 42));
        assertArrayEquals(new Object[]{42}, fields.flattenField(42));
        assertNull(fields.newField("missing", 42));
        assertNull(components.newComponent("missing", 42));
        assertThrows(IllegalArgumentException.class, () -> fields.flattenField("unregistered"));
        assertThrows(IllegalArgumentException.class, () -> components.flattenComponent(new MissingComponent()));
        assertThrows(NullPointerException.class, () -> fields.newField("integer", new Object[]{null}));
        assertThrows(NullPointerException.class, () -> components.newComponent("test", new Object[]{null}));
    }

    @Test
    void testScalarRoundTrips() {
        Object[][] values = {
                {(byte) 1}, {(short) 2}, {3}, {4L}, {1.5f}, {2.5d}, {true},
                {1f, 2f}, {1f, 2f, 3f}, {1f, 2f, 3f, 4f},
                {1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f},
                {1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 15f, 16f},
                {Integer.MIN_VALUE, Integer.MAX_VALUE}, {-1, 0, 16_777_217}, {1, -2, 3, -4}
        };
        ScalarType[] types = ScalarType.values();
        assertEquals(types.length, values.length);
        for (int i = 0; i < types.length; i++) {
            ScalarType type = types[i];
            Object value = type.newScalar(values[i]);
            assertNotNull(value, type.name());
            assertArrayEquals(values[i], type.flattenScalar(value), type.name());
            assertEquals(values[i].length, FlattenedScalarType.flattenedUnitCount(type));
            assertEquals(values[i].length, FlattenedScalarType.flatten(type).size());
            assertThrows(IllegalArgumentException.class, () -> type.flattenScalar("wrong"));
            assertEquals(-1, type.ordinalOffsetOfField("missing"));
            assertThrows(NullPointerException.class, () -> type.ordinalOffsetOfField(null));
        }

        assertThrows(NullPointerException.class, () -> FlattenedScalarType.flatten(null));
        assertThrows(NullPointerException.class, () -> FlattenedScalarType.flattenedUnitCount(null));
    }

    @Test
    void testEntityIndexBounds() {
        EntityManager entities = new EntityManager(emptyComponentRegistry());
        assertThrows(IndexOutOfBoundsException.class, () -> entities.getLatestGeneration(0));
        assertThrows(IndexOutOfBoundsException.class, () -> entities.getComponentTypes(-1));
        var handle = entities.createEntity(new MissingComponent());
        assertTrue(handle.valid());
        assertEquals(0, entities.getLatestGeneration(handle.index));
        assertEquals(List.of(MissingComponent.class), entities.getComponentTypes(handle.index));
        assertThrows(IndexOutOfBoundsException.class, () -> entities.getLatestGeneration(handle.index + 1));
        assertThrows(IndexOutOfBoundsException.class, () -> entities.getComponentTypes(handle.index + 1));
        assertTrue(handle.tryDestroy());
        assertFalse(handle.valid());
    }

    @Test
    void testSchedulerInputValidation() throws Exception {
        var homeField = Preconditions.checkNotNull(ReflectionUtils.getField(FMLInjectionData.class, "minecraftHome", File.class));
        File previousHome = (File) homeField.get();
        File previousLaunchHome = Launch.minecraftHome;
        try {
            homeField.set(temporaryDirectory.toFile());
            Launch.minecraftHome = temporaryDirectory.toFile();
            Class.forName(KirinoConfig.class.getName(), true, KirinoConfig.class.getClassLoader());
        } finally {
            homeField.set(previousHome);
            Launch.minecraftHome = previousLaunchHome;
        }

        ComponentRegistry components = new ComponentRegistry(new FieldRegistry(new StructRegistry()));
        EntityManager entities = new EntityManager(components);
        assertEquals(0, entities.createEntity().index);
        entities.flush();
        JobRegistry registry = new JobRegistry(components);
        registry.registerParallelJob(TestJob.class);
        registry.registerParallelJob(InvalidJob.class);
        registry.registerParallelJob(ExternalJob.class);
        JobScheduler scheduler = RuntimeBootstrap.newJobScheduler(registry);
        var handle = scheduler.executeParallelJob(entities, TestJob.class, null, Runnable::run);
        handle.future().join();
        assertFalse(handle.async());
        assertThrows(IllegalStateException.class,
                () -> scheduler.executeParallelJob(entities, InvalidJob.class, null, Runnable::run));
        assertThrows(IllegalArgumentException.class,
                () -> scheduler.executeParallelJob(entities, ExternalJob.class, null, Runnable::run));
        assertThrows(IllegalArgumentException.class,
                () -> scheduler.executeParallelJob(entities, ExternalJob.class, Map.of(), Runnable::run));
    }
}
