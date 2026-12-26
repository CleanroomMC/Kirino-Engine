package com.cleanroommc.kirino.engine.render.usage.task.job;

import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.job.JobDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.MeshletComponent;
import com.cleanroommc.kirino.engine.render.usage.scene.ChunkPosKey;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.CallbackDrivenChunkDelta;
import org.jspecify.annotations.NonNull;


public class MeshletDestroyJob implements ParallelJob {

    @JobExternalDataQuery(RenderJobDataKeys.CHUNK_DELTA)
    CallbackDrivenChunkDelta chunkDelta;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosX"})
    PrimitiveArray chunkPosXArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosY"})
    PrimitiveArray chunkPosYArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosZ"})
    PrimitiveArray chunkPosZArray;

    @Override
    public void execute(@NonNull EntityCommands commands, int index, int entityID, int threadOrdinal) {
        int chunkPosX = chunkPosXArray.getInt(index);
        int chunkPosY = chunkPosYArray.getInt(index);
        int chunkPosZ = chunkPosZArray.getInt(index);
        for (ChunkPosKey chunkPos : chunkDelta.chunksDestroyedLastFrame) {
            if (chunkPosX == chunkPos.x() && chunkPosY == chunkPos.y() && chunkPosZ == chunkPos.z()) {
                commands.tryDestroy(entityID);
                break;
            }
        }
    }

    @Override
    public void query(@NonNull EntityQuery entityQuery) {
        entityQuery.with(MeshletComponent.class);
    }

    @Override
    public int estimateWorkload(int index) {
        return chunkDelta.chunksDestroyedLastFrame.size();
    }
}
