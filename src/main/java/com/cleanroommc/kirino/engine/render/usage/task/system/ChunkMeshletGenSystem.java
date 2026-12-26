package com.cleanroommc.kirino.engine.render.usage.task.system;

import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.engine.render.usage.minecraft.utils.BlockMeshGenerator;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.MeshletCreateCallback;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.MeshletDestroyCallback;
import com.cleanroommc.kirino.engine.render.usage.task.job.ChunkMeshletGenJob;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import org.jspecify.annotations.NonNull;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

public class ChunkMeshletGenSystem extends CleanSystem {

    private final Map<String, Object> externalData;

    private final Executor executor;

    public ChunkMeshletGenSystem(
            ResourceStorage storage,
            ResourceSlot<BlockMeshGenerator> blockMeshGenerator,
            MeshletDestroyCallback meshletDestroyCallback,
            MeshletCreateCallback meshletCreateCallback,
            Executor executor) {

        externalData = new HashMap<>();
        externalData.put(RenderJobDataKeys.STORAGE, storage);
        externalData.put(RenderJobDataKeys.BLOCK_MESH_GENERATOR, blockMeshGenerator);
        externalData.put(RenderJobDataKeys.TEMP_BUFFERS, new ConcurrentHashMap<Integer, BufferBuilder>());
        externalData.put(RenderJobDataKeys.MESHLET_DESTROY_CALLBACK, meshletDestroyCallback);
        externalData.put(RenderJobDataKeys.MESHLET_CREATE_CALLBACK, meshletCreateCallback);
        this.executor = executor;
    }

    private int lod = 0;
    private ChunkProviderClient chunkProvider = null;
    private WorldClient world = null;

    public void setLod(int lod) {
        this.lod = lod;
    }

    public void setChunkProvider(ChunkProviderClient chunkProvider) {
        this.chunkProvider = chunkProvider;
    }

    public void setWorld(WorldClient world) {
        this.world = world;
    }

    public void releaseWorldReferences() {
        world = null;
        chunkProvider = null;
        externalData.remove(RenderJobDataKeys.WORLD);
        externalData.remove(RenderJobDataKeys.CHUNK_PROVIDER);
        ((Map<?, ?>) externalData.get(RenderJobDataKeys.TEMP_BUFFERS)).clear();
    }

    @Override
    public void update(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        externalData.put(RenderJobDataKeys.LOD, lod);
        externalData.put(RenderJobDataKeys.CHUNK_PROVIDER, chunkProvider);
        externalData.put(RenderJobDataKeys.WORLD, world);
        JobScheduler.ExecutionHandle handle = jobScheduler.executeParallelJob(
                entityManager,
                ChunkMeshletGenJob.class,
                externalData,
                executor);
        execution.updateExecutions(handle);
    }
}
