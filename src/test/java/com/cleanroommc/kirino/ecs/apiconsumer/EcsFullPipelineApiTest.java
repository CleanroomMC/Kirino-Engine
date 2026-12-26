package com.cleanroommc.kirino.ecs.apiconsumer;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.CleanEntityHandle;
import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.scan.CleanComponentSignature;
import com.cleanroommc.kirino.ecs.api.job.JobDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SingleFlow;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SystemExeFlowGraph;
import com.cleanroommc.kirino.ecs.api.world.CleanWorld;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.LongAdder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Timeout(60)
class EcsFullPipelineApiTest {

    private static final int ENTITY_COUNT = 25_000;
    private static final int CREATED_VALUE_OFFSET = 1_000_000;

    @TempDir Path home;

    private static void runFlow(PipelineWorld world, PipelineSystem system) {
        SingleFlow<PipelineSystem> flow = SingleFlow.newBuilder(world, PipelineSystem.class)
                .addTransition(system, SystemExeFlowGraph.START_NODE, SystemExeFlowGraph.END_NODE)
                .build();
        flow.execute();
        assertFalse(flow.isExecuting());
    }

    private static final class PipelineWorld extends CleanWorld {

        private PipelineWorld(CleanECSRuntime runtime) {
            super(runtime.entityManager, runtime.jobScheduler);
        }

        @Override
        public void update() {
            flushECS();
        }
    }

    private static final class PipelineSystem extends CleanSystem {

        private final Executor workers;
        private final Class<? extends ParallelJob> job;
        private final Map<String, Object> externalData;
        private JobScheduler.ExecutionHandle lastExecution;

        private PipelineSystem(Executor workers, Class<? extends ParallelJob> job, Map<String, Object> externalData) {
            this.workers = workers;
            this.job = job;
            this.externalData = externalData;
        }

        @Override
        public final void update(@NonNull EntityManager entities, @NonNull JobScheduler scheduler) {
            lastExecution = scheduler.executeParallelJob(entities, job, externalData, workers);
            execution.updateExecutions(lastExecution);
        }
    }

    @CleanComponentSignature
    public static final class PipelineValue implements CleanComponent {

        public int value;
    }

    @CleanComponentSignature
    public static final class PipelineMarker implements CleanComponent {

        public int processed;
    }

    public static final class MutationJob implements ParallelJob {

        @JobDataQuery(componentClass = PipelineValue.class, fieldAccessChain = "value")
        private PrimitiveArray values;
        @JobExternalDataQuery("callbacks")
        private PipelineCounters callbacks;

        @Override
        public void query(@NonNull EntityQuery query) {
            query.with(PipelineValue.class);
        }

        @Override
        public int estimateWorkload(int row) {
            return 1;
        }

        @Override
        public void execute(@NonNull EntityCommands commands, int row, int entityID, int partition) {
            values.setInt(row, values.getInt(row) + 1);
            if (entityID % 5 == 0) {
                commands.tryDestroy(entityID);
            } else if (entityID % 4 == 0) {
                commands.tryAddComponent(entityID, new PipelineMarker());
            }

            if (entityID % 31 == 0) {
                PipelineValue created = new PipelineValue();
                created.value = -entityID;
                commands.createEntity(null, context -> {
                    PipelineValue value = context.getComponent(PipelineValue.class);
                    value.value += CREATED_VALUE_OFFSET;
                    callbacks.createdCount.increment();
                    callbacks.createdValueSum.add(value.value);
                }, created);
            }
        }
    }

    public static final class MarkerJob implements ParallelJob {

        @JobDataQuery(componentClass = PipelineValue.class, fieldAccessChain = "value")
        private PrimitiveArray values;
        @JobDataQuery(componentClass = PipelineMarker.class, fieldAccessChain = "processed")
        private PrimitiveArray processed;

        @Override
        public void query(@NonNull EntityQuery query) {
            query.with(PipelineValue.class).with(PipelineMarker.class);
        }

        @Override
        public int estimateWorkload(int row) {
            return 1;
        }

        @Override
        public void execute(@NonNull EntityCommands commands, int row, int entityID, int partition) {
            values.setInt(row, values.getInt(row) + 100);
            processed.setInt(row, 1);
        }
    }

    public static final class AggregateJob implements ParallelJob {

        @JobDataQuery(componentClass = PipelineValue.class, fieldAccessChain = "value")
        private PrimitiveArray values;
        @JobExternalDataQuery("aggregate")
        private Aggregate aggregate;

        @Override
        public void query(@NonNull EntityQuery query) {
            query.with(PipelineValue.class);
        }

        @Override
        public int estimateWorkload(int row) {
            return 1;
        }

        @Override
        public void execute(@NonNull EntityCommands commands, int row, int entityID, int partition) {
            aggregate.entityCount.increment();
            aggregate.valueSum.add(values.getInt(row));
        }
    }

    public static final class PipelineCounters {

        private final LongAdder createdCount = new LongAdder();
        private final LongAdder createdValueSum = new LongAdder();
        private final LongAdder destroyedCount = new LongAdder();
        private final LongAdder destroyedValueSum = new LongAdder();
    }

    public static final class Aggregate {

        private final LongAdder entityCount = new LongAdder();
        private final LongAdder valueSum = new LongAdder();
    }

    @Test
    void testNextPassSeesCommittedChanges() throws Exception {
        PipelineCounters callbacks = new PipelineCounters();
        try (CleanECSRuntime runtime = RuntimeApiTest.runtime(home, MutationJob.class, MarkerJob.class,
                AggregateJob.class);
                var workers = Executors.newFixedThreadPool(4)) {
            PipelineWorld world = new PipelineWorld(runtime);
            CleanEntityHandle[] handles = new CleanEntityHandle[ENTITY_COUNT];
            for (int id = 0; id < handles.length; id++) {
                PipelineValue value = new PipelineValue();
                value.value = id;
                if (id % 97 == 0) {
                    handles[id] = runtime.entityManager.createEntity(context -> {
                        int destroyedValue = context.getComponent(PipelineValue.class).value;
                        callbacks.destroyedCount.increment();
                        callbacks.destroyedValueSum.add(destroyedValue);
                    }, null, value);
                } else {
                    handles[id] = runtime.entityManager.createEntity(value);
                }
            }

            world.update();

            PipelineSystem mutationSystem = new PipelineSystem(workers, MutationJob.class,
                    Map.of("callbacks", callbacks));
            runFlow(world, mutationSystem);
            if (Runtime.getRuntime().availableProcessors() > 1) {
                assertTrue(mutationSystem.lastExecution.async());
                assertTrue(mutationSystem.lastExecution.totalThreadCount() > 1);
            }

            int createdCount = 0;
            int destroyedCount = 0;
            long expectedCreatedValueSum = 0;
            long expectedDestroyedValueSum = 0;
            long expectedAggregateValueSum = 0;
            for (int id = 0; id < handles.length; id++) {
                boolean destroyed = id % 5 == 0;
                boolean marked = !destroyed && id % 4 == 0;
                if (destroyed) {
                    destroyedCount++;
                } else {
                    expectedAggregateValueSum += id + 1L;
                    if (marked) {
                        expectedAggregateValueSum += 100;
                    }
                }

                if (id % 31 == 0) {
                    createdCount++;
                    long createdValue = CREATED_VALUE_OFFSET - id;
                    expectedCreatedValueSum += createdValue;
                    expectedAggregateValueSum += createdValue;
                }

                if (id % 485 == 0) {
                    expectedDestroyedValueSum += id + 1L;
                }

                assertEquals(!destroyed, handles[id].valid(), "validity before commit id=" + id);
                assertEquals(marked, handles[id].contains(PipelineMarker.class), "projected marker id=" + id);
            }

            world.update();
            assertEquals(createdCount, callbacks.createdCount.sum());
            assertEquals(expectedCreatedValueSum, callbacks.createdValueSum.sum());
            assertEquals((ENTITY_COUNT + 484L) / 485L, callbacks.destroyedCount.sum());
            assertEquals(expectedDestroyedValueSum, callbacks.destroyedValueSum.sum());

            runFlow(world, new PipelineSystem(workers, MarkerJob.class, null));
            world.update();

            for (int id = 0; id < handles.length; id++) {
                if (id % 5 == 0) {
                    assertFalse(handles[id].isAlive(), "destroyed id=" + id);
                    continue;
                }

                int expectedValue = id + 1 + (id % 4 == 0 ? 100 : 0);
                assertEquals(expectedValue, handles[id].readComponent(PipelineValue.class).orElseThrow().value,
                        "value id=" + id);
                assertEquals(id % 4 == 0, handles[id].contains(PipelineMarker.class), "marker id=" + id);
                if (id % 4 == 0) {
                    assertEquals(1, handles[id].readComponent(PipelineMarker.class).orElseThrow().processed,
                            "processed marker id=" + id);
                }
            }

            Aggregate aggregate = new Aggregate();
            runFlow(world, new PipelineSystem(workers, AggregateJob.class, Map.of("aggregate", aggregate)));
            assertEquals(ENTITY_COUNT - destroyedCount + createdCount, aggregate.entityCount.sum());
            assertEquals(expectedAggregateValueSum, aggregate.valueSum.sum());
        }
    }
}
