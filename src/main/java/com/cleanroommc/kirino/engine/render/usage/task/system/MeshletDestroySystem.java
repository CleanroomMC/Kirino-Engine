package com.cleanroommc.kirino.engine.render.usage.task.system;

import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.CallbackDrivenChunkDelta;
import com.cleanroommc.kirino.engine.render.usage.task.job.MeshletDestroyJob;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

public class MeshletDestroySystem extends CleanSystem {

    private final Map<String, Object> externalData;

    private final Executor executor;

    public MeshletDestroySystem(CallbackDrivenChunkDelta chunkDelta, Executor executor) {
        externalData = new HashMap<>();
        externalData.put(RenderJobDataKeys.CHUNK_DELTA, chunkDelta);
        this.executor = executor;
    }

    @Override
    public void update(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        JobScheduler.ExecutionHandle handle = jobScheduler.executeParallelJob(
                entityManager,
                MeshletDestroyJob.class,
                externalData,
                executor);
        execution.updateExecutions(handle);
    }
}
