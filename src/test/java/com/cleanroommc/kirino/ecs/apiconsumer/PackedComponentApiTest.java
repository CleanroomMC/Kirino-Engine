package com.cleanroommc.kirino.ecs.apiconsumer;

import com.cleanroommc.kirino.config.KirinoConfig;
import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.CleanEntityHandle;
import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.cleanroommc.kirino.ecs.api.component.scan.CleanComponentSignature;
import com.cleanroommc.kirino.ecs.api.job.JobDataQuery;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class PackedComponentApiTest {

    @CleanComponentSignature
    public static class Particle implements CleanComponent {

        @Packed(group = 1)
        public Vector3f position = new Vector3f();
        @Packed(group = 1)
        public float velocity;
        @Packed(group = 2)
        public byte flags;
        @Packed(group = 2)
        public Vector3i grid = new Vector3i();
        public int id;
    }

    public static class Integrate implements ParallelJob {

        @JobDataQuery(componentClass = Particle.class, fieldAccessChain = {"position", "x"})
        private PrimitiveArray x;
        @JobDataQuery(componentClass = Particle.class, fieldAccessChain = {"velocity"})
        private PrimitiveArray velocity;
        @JobDataQuery(componentClass = Particle.class, fieldAccessChain = {"flags"})
        private PrimitiveArray flags;
        @JobDataQuery(componentClass = Particle.class, fieldAccessChain = {"grid", "z"})
        private PrimitiveArray gridZ;
        @JobDataQuery(componentClass = Particle.class, fieldAccessChain = {"id"})
        private PrimitiveArray ids;

        @Override
        public void query(@NonNull EntityQuery query) {
            query.with(Particle.class);
        }

        @Override
        public int estimateWorkload(int index) {
            return KirinoConfig.NEEDS_RESTART.targetWorkloadPerThread;
        }

        @Override
        public void execute(@NonNull EntityCommands commands, int index, int entityID, int threadOrdinal) {
            assertEquals(ids.getInt(index) + 1, velocity.getFloat(index));
            x.setFloat(index, x.getFloat(index) + velocity.getFloat(index));
            flags.setByte(index, (byte) (flags.getByte(index) + 1));
            gridZ.setInt(index, gridZ.getInt(index) - 1);
        }
    }

    @Test
    void testJobWritesSurviveMigration(@TempDir Path home) throws Exception {
        try (CleanECSRuntime runtime = RuntimeApiTest.runtime(home, Integrate.class);
             var workers = Executors.newFixedThreadPool(4)) {

            CleanEntityHandle[] handles = new CleanEntityHandle[512];
            AtomicInteger destroyed = new AtomicInteger();
            for (int i = 0; i < handles.length; i++) {
                int id = i;
                Particle particle = new Particle();
                particle.id = id;
                particle.velocity = id + 1;
                particle.flags = (byte) id;
                particle.grid.set(-id, Integer.MIN_VALUE, Integer.MAX_VALUE - id);
                handles[i] = runtime.entityManager.createEntity(context -> {
                    assertEquals(id, context.getInt(Particle.class, "id"));
                    assertEquals(id + 2f * (id + 1), context.getFloat(Particle.class, "position", "x"));
                    assertEquals((byte) (id + 2), context.getByte(Particle.class, "flags"));
                    assertEquals(Integer.MAX_VALUE - id - 2, context.getInt(Particle.class, "grid", "z"));
                    destroyed.incrementAndGet();
                }, context -> context.getComponent(Particle.class).position.x = id, particle);
            }

            runtime.entityManager.flush();
            var run = runtime.jobScheduler.executeParallelJob(runtime.entityManager, Integrate.class, null, workers);
            run.future().join();
            if (Runtime.getRuntime().availableProcessors() > 1) {
                assertTrue(run.async());
            }

            for (int i = 1; i < handles.length; i += 2) {
                assertTrue(handles[i].tryAddComponent(new RuntimeApiTest.Value()));
            }

            runtime.entityManager.flush();
            runtime.jobScheduler.executeParallelJob(runtime.entityManager, Integrate.class, null, workers).future().join();
            for (int i = 1; i < handles.length; i += 2) {
                assertTrue(handles[i].tryRemoveComponent(RuntimeApiTest.Value.class));
            }

            runtime.entityManager.flush();
            for (int i = 0; i < handles.length; i++) {
                Particle copy = handles[i].readComponent(Particle.class).orElseThrow();
                assertEquals(i + 2f * (i + 1), copy.position.x);
                assertEquals(i + 1, copy.velocity);
                assertEquals((byte) (i + 2), copy.flags);
                assertEquals(new Vector3i(-i, Integer.MIN_VALUE, Integer.MAX_VALUE - i - 2), copy.grid);
                assertEquals(i, copy.id);
            }

            runtime.reset();
            assertEquals(handles.length, destroyed.get());
            assertFalse(handles[0].valid());
        }
    }
}
