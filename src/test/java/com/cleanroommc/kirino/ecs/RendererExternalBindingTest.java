package com.cleanroommc.kirino.ecs;

import com.cleanroommc.common.CleanroomEnvironment;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.scan.event.ComponentScanningEvent;
import com.cleanroommc.kirino.ecs.api.component.scan.event.StructScanningEvent;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SingleFlow;
import com.cleanroommc.kirino.ecs.api.world.CleanWorld;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.MeshletComponent;
import com.cleanroommc.kirino.engine.render.usage.ecs.struct.BlockInfo;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.CallbackDrivenChunkDelta;
import com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.MeshletGpuWriterContext;
import com.cleanroommc.kirino.engine.render.usage.scene.scheduler.RendererTestSupport;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.engine.render.usage.task.job.*;
import com.cleanroommc.kirino.engine.render.usage.task.system.*;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import net.minecraftforge.fml.relauncher.Side;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.invoke.MethodHandle;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.buffer.MeshletConstants.MESHLET_STRIDE_BYTES;
import static org.junit.jupiter.api.Assertions.*;

class RendererExternalBindingTest {

    private static ComponentRegistry rendererComponents() throws ClassNotFoundException {
        CleanroomEnvironment.setSide(Side.CLIENT);
        StructRegistry structs = new StructRegistry();
        FieldRegistry fields = new FieldRegistry(structs);
        for (ScalarType scalar : ScalarType.values()) {
            fields.registerFieldType(scalar.name().toLowerCase(Locale.ROOT), scalar.clazz, new FieldDef(scalar));
        }

        StructScanningEvent structEvent = new StructScanningEvent();
        structEvent.register("com.cleanroommc.kirino.engine.render.usage.ecs.struct");
        for (var plan : StructScanningHelper.scanStructClasses(structEvent, fields)) {
            Class<?> type = Class.forName(plan.structClass());
            structs.registerStructType(plan.structName(), type, plan.memberLayout(), plan.structDef());
            fields.registerFieldType(plan.structName(), type, new FieldDef(plan.structName()));
        }

        structs.lock();
        fields.lock();
        ComponentRegistry components = new ComponentRegistry(fields);
        ComponentScanningEvent componentEvent = new ComponentScanningEvent();
        componentEvent.register("com.cleanroommc.kirino.engine.render.usage.ecs.component");
        for (var plan : ComponentScanningHelper.scanComponentClasses(componentEvent, fields)) {
            components.registerComponent(plan.componentName(), Class.forName(plan.componentClass()).asSubclass(CleanComponent.class),
                    plan.memberLayout(), plan.fieldTypeNames());
        }

        components.lock();
        return components;
    }

    private static MeshletComponent meshlet(int id, int count, ByteBuffer expected) throws ReflectiveOperationException {
        MeshletComponent value = new MeshletComponent();
        value.meshletId = id;
        value.blockCount = count;
        value.normal.set(1.25f, -2.5f, 0.75f);
        value.chunkPosX = -7;
        value.chunkPosY = 11;
        value.chunkPosZ = 37;
        expected.position(id * MESHLET_STRIDE_BYTES);
        expected.putFloat(1.25f).putFloat(-2.5f).putFloat(0.75f).putFloat(0);
        expected.putInt(-7).putInt(11).putInt(37).putInt(count);
        int word = id * 1000;
        for (int i = 0; i < 32; i++) {
            var block = value.getBlock(i);
            for (String face : List.of("xPlus", "xMinus", "yPlus", "yMinus", "zPlus", "zMinus")) {
                for (int vertex = 0; vertex < 4; vertex++) {
                    BlockInfo.class.getField(face + "FaceTexCoord" + vertex).setInt(block.blockInfo, ++word);
                    expected.putInt(word);
                }
            }

            block.positionAndFaceMask = ++word;
            expected.putInt(word).putInt(0).putInt(0).putInt(0);
        }

        assertEquals((id + 1) * MESHLET_STRIDE_BYTES, expected.position());
        return value;
    }

    private static final class MethodHolder {

        static final MethodHandle DATA = Preconditions.checkNotNull(
                ReflectionUtils.getFieldGetter(ChunkMeshletGenSystem.class, "externalData", Map.class));

        @SuppressWarnings("unchecked")
        static Map<String, Object> data(ChunkMeshletGenSystem system) throws Throwable {
            return (Map<String, Object>) DATA.invokeExact(system);
        }
    }

    @Test
    void testPackedMeshletSlotWrites(@TempDir Path home) throws Exception {
        RendererTestSupport.initializeConfig(home);
        ComponentRegistry components = rendererComponents();
        SchemaLayout layout = components.getLayout(MeshletComponent.class);
        assertEquals(4, layout.packedLayouts().size());
        for (int i = 0; i < 32; i++) {
            assertEquals(i / 8 + 1, layout.resolve("block" + i, "positionAndFaceMask").packedGroup());
        }

        JobRegistry jobs = new JobRegistry(components);
        jobs.registerParallelJob(MeshletBufferWriteJob.class);
        EntityManager entities = new EntityManager(components);
        ByteBuffer output = ByteBuffer.allocateDirect(3 * MESHLET_STRIDE_BYTES).order(ByteOrder.nativeOrder());
        ByteBuffer expected = ByteBuffer.allocate(output.capacity()).order(output.order());
        for (int offset = 0; offset < output.capacity(); offset += Integer.BYTES) {
            output.putInt(offset, -1);
            expected.putInt(offset, -1);
        }

        entities.createEntity(meshlet(2, 32, expected));
        entities.createEntity(new MeshletComponent());
        entities.createEntity(meshlet(0, 1, expected));
        entities.flush();
        MeshletGpuWriterContext writer = new MeshletGpuWriterContext(null, null) {

            @Override
            @NonNull
            public ByteBuffer getNewByteBufferView() {
                return output.duplicate().order(output.order());
            }

            @Override
            public int getByteBufferPosition(int meshletId) {
                return meshletId * MESHLET_STRIDE_BYTES;
            }
        };

        RuntimeBootstrap.newJobScheduler(jobs).executeParallelJob(
                entities,
                MeshletBufferWriteJob.class,
                Map.of(RenderJobDataKeys.MESHLET_GPU_WRITER, writer),
                Runnable::run).future().join();
        assertEquals(-1, expected.rewind().mismatch(output));
    }

    @Test
    void testRendererJobKeysMatchProducers() throws Throwable {
        ComponentRegistry components = rendererComponents();
        JobRegistry registry = new JobRegistry(components);
        List<Class<? extends ParallelJob>> jobs = List.of(ChunkMeshletGenJob.class, ChunkPrioritizationJob.class,
                MeshletDebugJob.class, MeshletDestroyJob.class, MeshletBufferWriteJob.class);
        for (var type : jobs) {
            registry.registerParallelJob(type);
            for (var field : type.getDeclaredFields()) {
                JobExternalDataQuery annotation = field.getAnnotation(JobExternalDataQuery.class);
                if (annotation != null) {
                    assertFalse(annotation.value().isBlank());
                    assertNotEquals(field.getName(), annotation.value());
                }
            }
        }

        EntityManager entities = new EntityManager(components);
        var scheduler = RuntimeBootstrap.newJobScheduler(registry);
        CleanWorld world = new CleanWorld(entities, scheduler) {

            @Override
            public void update() {
            }
        };
        List<CleanSystem> producers = List.of(
                new ChunkMeshletGenSystem(null, null, null, null, Runnable::run),
                new ChunkPrioritizationSystem(null, Runnable::run),
                new MeshletDebugSystem(null, null, Runnable::run),
                new MeshletDestroySystem(new CallbackDrivenChunkDelta(), Runnable::run),
                new MeshletBufferWriteSystem(null, Runnable::run));
        for (CleanSystem producer : producers) {
            SingleFlow.newBuilder(world, producer.getClass())
                    .addTransition(producer, SingleFlow.START_NODE, SingleFlow.END_NODE)
                    .build()
                    .execute();
        }

        ChunkMeshletGenSystem generation = (ChunkMeshletGenSystem) producers.getFirst();
        Map<String, Object> generationData = MethodHolder.data(generation);
        assertTrue(generationData.containsKey(RenderJobDataKeys.WORLD));
        assertTrue(generationData.containsKey(RenderJobDataKeys.CHUNK_PROVIDER));
        generation.releaseWorldReferences();
        assertFalse(generationData.containsKey(RenderJobDataKeys.WORLD));
        assertFalse(generationData.containsKey(RenderJobDataKeys.CHUNK_PROVIDER));
        Object buffers = generationData.get(RenderJobDataKeys.TEMP_BUFFERS);
        assertTrue(assertInstanceOf(Map.class, buffers).isEmpty());
        entities.flush();
    }
}
