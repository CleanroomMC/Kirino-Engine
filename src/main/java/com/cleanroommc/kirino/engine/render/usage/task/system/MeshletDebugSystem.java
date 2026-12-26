package com.cleanroommc.kirino.engine.render.usage.task.system;

import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.engine.render.core.debug.gizmos.GizmosManager;
import com.cleanroommc.kirino.engine.render.usage.task.job.MeshletDebugJob;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executor;

public class MeshletDebugSystem extends CleanSystem {

    private final Map<String, Object> externalData;

    private final Executor executor;

    public MeshletDebugSystem(ResourceStorage storage, ResourceSlot<GizmosManager> gizmosManager, Executor executor) {
        externalData = new HashMap<>();
        externalData.put(RenderJobDataKeys.STORAGE, storage);
        externalData.put(RenderJobDataKeys.GIZMOS_MANAGER, gizmosManager);
        this.executor = executor;
    }

    @Override
    public void update(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        JobScheduler.ExecutionHandle handle = jobScheduler.executeParallelJob(
                entityManager,
                MeshletDebugJob.class,
                externalData,
                executor);
        execution.updateExecutions(handle);
    }
}
