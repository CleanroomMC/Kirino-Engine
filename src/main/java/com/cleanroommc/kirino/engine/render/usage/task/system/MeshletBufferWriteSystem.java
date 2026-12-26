package com.cleanroommc.kirino.engine.render.usage.task.system;

import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.MeshletGpuWriterContext;
import com.cleanroommc.kirino.engine.render.usage.task.job.MeshletBufferWriteJob;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

public class MeshletBufferWriteSystem extends CleanSystem {

    private final Map<String, Object> externalData;

    private final Executor executor;

    public MeshletBufferWriteSystem(MeshletGpuWriterContext meshletGpuWriterContext, Executor executor) {
        externalData = new HashMap<>();
        externalData.put(RenderJobDataKeys.MESHLET_GPU_WRITER, meshletGpuWriterContext);
        this.executor = executor;
    }

    @Override
    public void update(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        JobScheduler.ExecutionHandle handle = jobScheduler.executeParallelJob(
                entityManager,
                MeshletBufferWriteJob.class,
                externalData,
                executor);
        execution.updateExecutions(handle);
    }
}
