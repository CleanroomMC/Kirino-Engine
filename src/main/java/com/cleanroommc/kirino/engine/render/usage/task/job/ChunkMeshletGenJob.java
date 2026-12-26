package com.cleanroommc.kirino.engine.render.usage.task.job;

import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.job.JobDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.MeshletComponent;
import com.cleanroommc.kirino.engine.render.usage.ecs.struct.AABB;
import com.cleanroommc.kirino.engine.render.usage.ecs.struct.Block;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.ChunkComponent;
import com.cleanroommc.kirino.engine.render.usage.minecraft.semantic.BlockModelType;
import com.cleanroommc.kirino.engine.render.usage.minecraft.semantic.BlockRenderingType;
import com.cleanroommc.kirino.engine.render.usage.minecraft.semantic.BlockUnifier;
import com.cleanroommc.kirino.engine.render.usage.minecraft.utils.BlockMeshGenerator;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.MeshletCreateCallback;
import com.cleanroommc.kirino.engine.render.usage.scene.callback.MeshletDestroyCallback;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableList;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.Chunk;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.jspecify.annotations.NonNull;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class ChunkMeshletGenJob implements ParallelJob {

    // todo
    /**
     * <p><b>0</b>: opaque</p>
     * <p><b>1</b>: transparent</p>
     * <p><b>2</b>: cutout</p>
     */
    int pass = 0;

    @JobExternalDataQuery(RenderJobDataKeys.STORAGE)
    ResourceStorage storage;

    @JobExternalDataQuery(RenderJobDataKeys.TEMP_BUFFERS)
    ConcurrentHashMap<Integer, BufferBuilder> tempBuffers;

    @JobExternalDataQuery(RenderJobDataKeys.LOD)
    int lod;

    @JobExternalDataQuery(RenderJobDataKeys.MESHLET_DESTROY_CALLBACK)
    MeshletDestroyCallback meshletDestroyCallback;

    @JobExternalDataQuery(RenderJobDataKeys.MESHLET_CREATE_CALLBACK)
    MeshletCreateCallback meshletCreateCallback;

    @JobExternalDataQuery(RenderJobDataKeys.CHUNK_PROVIDER)
    ChunkProviderClient chunkProvider;

    @JobExternalDataQuery(RenderJobDataKeys.WORLD)
    WorldClient world;

    @JobExternalDataQuery(RenderJobDataKeys.BLOCK_MESH_GENERATOR)
    ResourceSlot<BlockMeshGenerator> blockMeshGenerator;

    @JobDataQuery(componentClass = ChunkComponent.class, fieldAccessChain = {"chunkPosX"})
    PrimitiveArray chunkPosXArray;

    @JobDataQuery(componentClass = ChunkComponent.class, fieldAccessChain = {"chunkPosY"})
    PrimitiveArray chunkPosYArray;

    @JobDataQuery(componentClass = ChunkComponent.class, fieldAccessChain = {"chunkPosZ"})
    PrimitiveArray chunkPosZArray;

    @JobDataQuery(componentClass = ChunkComponent.class, fieldAccessChain = {"isDirty"})
    PrimitiveArray isDirtyArray;

    @JobDataQuery(componentClass = ChunkComponent.class, fieldAccessChain = {"lod"})
    PrimitiveArray lodArray;

    @Override
    public void query(@NonNull EntityQuery entityQuery) {
        entityQuery.with(ChunkComponent.class);
    }

    @Override
    public int estimateWorkload(int index) {
        if (!isDirtyArray.getBool(index)) {
            return 1;
        }
        if (lodArray.getInt(index) != lod) {
            return 1;
        }

        return 4096 * 2;
    }

    record ChunkCluster(
            int chunkX, int chunkY, int chunkZ,
            Chunk center,
            Chunk xPlus,
            Chunk xMinus,
            Chunk zPlus,
            Chunk zMinus) {
    }

    final static ImmutableList<Vector3i> FACE_DIRS = ImmutableList.of(
            new Vector3i(1, 0, 0),
            new Vector3i(-1, 0, 0),
            new Vector3i(0, 1, 0),
            new Vector3i(0, -1, 0),
            new Vector3i(0, 0, 1),
            new Vector3i(0, 0, -1));

    final static int FACE_X_POS = 0b100000;
    final static int FACE_X_NEG = 0b010000;
    final static int FACE_Y_POS = 0b001000;
    final static int FACE_Y_NEG = 0b000100;
    final static int FACE_Z_POS = 0b000010;
    final static int FACE_Z_NEG = 0b000001;

    final static double MESHLET_MAX_ANGLE = 1.1f * Math.PI / 2f;
    final static int MESHLET_MAX_SIZE = 32;

    int[][][] faceMask = new int[16][16][16];
    boolean[][][] visited = new boolean[16][16][16];

    @Override
    public void execute(@NonNull EntityCommands commands, int index, int entityID, int threadOrdinal) {
        Preconditions.checkState(pass == 0 || pass == 1 || pass == 2,
                "Invalid pass number %s. Must be either 0 or 1 or 2.", pass);

        if (!isDirtyArray.getBool(index)) {
            return;
        }
        if (lodArray.getInt(index) != lod) {
            return;
        }

        isDirtyArray.setBool(index, false);

        int chunkX = chunkPosXArray.getInt(index);
        int chunkY = chunkPosYArray.getInt(index);
        int chunkZ = chunkPosZArray.getInt(index);

        ChunkCluster chunkCluster = new ChunkCluster(
                chunkX, chunkY, chunkZ,
                chunkProvider.provideChunk(chunkX, chunkZ),
                chunkProvider.provideChunk(chunkX + 1, chunkZ),
                chunkProvider.provideChunk(chunkX - 1, chunkZ),
                chunkProvider.provideChunk(chunkX, chunkZ + 1),
                chunkProvider.provideChunk(chunkX, chunkZ - 1));

        buildFaceMask(faceMask, chunkCluster);

        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    visited[x][y][z] = false;
                }
            }
        }

        BufferBuilder bufferBuilder = tempBuffers.computeIfAbsent(threadOrdinal, k -> new BufferBuilder(169));

        regionGrowing(faceMask, visited, chunkCluster, commands, bufferBuilder);
    }

    /**
     * <p>Notice: a chunk is a 16x16x16 cube here, and xyz is a local coordinate inside this cube.</p>
     *
     * Returns whether the target position has a block or not depending on the current pass, opaque or transparent.
     * <br>
     * <br>
     * If at least two arguments equal to -1 or 16 (i.e. the coordinate lies exactly on the edge of the 18x18x18 cube),
     * then this method straight up returns <code>false</code>.
     * <br>
     * <br>
     * If world y-coordinate is less than 0 or greater than 255,
     * then this method straight up returns <code>false</code>.
     *
     * @param x Local x-coordinate. Domain: [-1, 16]. -1 and 16 corresponds to two neighbor chunks.
     * @param y Local y-coordinate. Domain: [-1, 16]. -1 and 16 corresponds to two neighbor chunks.
     * @param z Local z-coordinate. Domain: [-1, 16]. -1 and 16 corresponds to two neighbor chunks.
     */
    boolean blockExists(ChunkCluster chunkCluster, int x, int y, int z) {
        Preconditions.checkArgument(x >= -1 && x <= 16,
                "Argument \"x\"=%s must be between [-1, 16].", x);
        Preconditions.checkArgument(y >= -1 && y <= 16,
                "Argument \"y\"=%s must be between [-1, 16].", y);
        Preconditions.checkArgument(z >= -1 && z <= 16,
                "Argument \"z\"=%s must be between [-1, 16].", z);

        if ((x == -1 || x == 16) && (y == -1 || y == 16) && (z == -1 || z == 16)) {
            return false;
        }
        if ((x == -1 || x == 16) && (y == -1 || y == 16)) {
            return false;
        }
        if ((x == -1 || x == 16) && (z == -1 || z == 16)) {
            return false;
        }
        if ((y == -1 || y == 16) && (z == -1 || z == 16)) {
            return false;
        }
        int yWorldCoord = chunkCluster.chunkY * 16;
        if (yWorldCoord + y < 0 || yWorldCoord + y > 255) {
            return false;
        }

        IBlockState result = null;
        if (x == -1) {
            result = chunkCluster.xMinus.getBlockState(15, yWorldCoord + y, z);
        } else if (x == 16) {
            result = chunkCluster.xPlus.getBlockState(0, yWorldCoord + y, z);
        } else if (z == -1) {
            result = chunkCluster.zMinus.getBlockState(x, yWorldCoord + y, 15);
        } else if (z == 16) {
            result = chunkCluster.zPlus.getBlockState(x, yWorldCoord + y, 0);
        } else if (y == -1 || y == 16) {
            result = chunkCluster.center.getBlockState(x, yWorldCoord + y, z);
        } else {
            // exactly inside the 16x16x16 cube
            result = chunkCluster.center.getBlockState(x, yWorldCoord + y, z);
        }

        Preconditions.checkNotNull(result); // impossible to be null
        Preconditions.checkNotNull(Blocks.AIR); // impossible to be null

        if (result == Blocks.AIR.getDefaultState()) {
            return false;
        }

        if (BlockUnifier.getBlockModelType(result) != BlockModelType.FULL_BLOCK) {
            return false;
        }

        if (pass == 0) {
            return BlockUnifier.getBlockRenderingType(result) == BlockRenderingType.OPAQUE;
        } else if (pass == 1) {
            return BlockUnifier.getBlockRenderingType(result) == BlockRenderingType.TRANSPARENT;
        } else if (pass == 2) {
            return BlockUnifier.getBlockRenderingType(result) == BlockRenderingType.CUTOUT;
        }

        return false; // impossible
    }

    void buildFaceMask(int[][][] faceMask, ChunkCluster chunkCluster) {
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    faceMask[x][y][z] = 0;
                    if (blockExists(chunkCluster, x, y, z)) {
                        for (int i = 0; i < FACE_DIRS.size(); i++) {
                            Vector3i dir = FACE_DIRS.get(i);
                            int mask = 1 << (5 - i);
                            // neighbor doesn't exist -> face exists
                            if (!blockExists(chunkCluster, x + dir.x, y + dir.y, z + dir.z)) {
                                faceMask[x][y][z] |= mask;
                            }
                        }
                    }
                }
            }
        }
    }

    Vector3f dominantNormal(int faceMask) {
        float x = 0f, y = 0f, z = 0f;
        if ((faceMask & FACE_X_POS) != 0 && (faceMask & FACE_X_NEG) != 0) {
            x += 2f;
        } else {
            if ((faceMask & FACE_X_POS) != 0) {
                x += 1f;
            }
            if ((faceMask & FACE_X_NEG) != 0) {
                x -= 1f;
            }
        }
        if ((faceMask & FACE_Y_POS) != 0 && (faceMask & FACE_Y_NEG) != 0) {
            y += 2f;
        } else {
            if ((faceMask & FACE_Y_POS) != 0) {
                y += 1f;
            }
            if ((faceMask & FACE_Y_NEG) != 0) {
                y -= 1f;
            }
        }
        if ((faceMask & FACE_Z_POS) != 0 && (faceMask & FACE_Z_NEG) != 0) {
            z += 2f;
        } else {
            if ((faceMask & FACE_Z_POS) != 0) {
                z += 1f;
            }
            if ((faceMask & FACE_Z_NEG) != 0) {
                z -= 1f;
            }
        }
        return (new Vector3f(x, y, z)).normalize();
    }

    void regionGrowing(
            int[][][] faceMask,
            boolean[][][] visited,
            ChunkCluster chunkCluster,
            EntityCommands commands,
            BufferBuilder bufferBuilder) {

        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {

                    if (faceMask[x][y][z] == 0) {
                        continue;
                    }
                    if (visited[x][y][z]) {
                        continue;
                    }

                    Block voxel = new Block(x, y, z, faceMask[x][y][z]);

                    List<Block> cluster = new ArrayList<>();
                    Deque<Block> queue = new ArrayDeque<>();

                    cluster.add(voxel);
                    queue.offerLast(voxel);
                    visited[x][y][z] = true;

                    Vector3f meshletNormal = dominantNormal(faceMask[x][y][z]);

                    Block v;
                    while ((v = queue.pollFirst()) != null) {
                        for (Vector3i dir : FACE_DIRS) {
                            int nx = v.position.x + dir.x;
                            int ny = v.position.y + dir.y;
                            int nz = v.position.z + dir.z;
                            // ignore if it's out of the bounds
                            if (nx == -1 || nx == 16 || ny == -1 || ny == 16 || nz == -1 || nz == 16) {
                                continue;
                            }
                            // ignore if it's not the surface
                            if (faceMask[nx][ny][nz] == 0) {
                                continue;
                            }
                            if (visited[nx][ny][nz]) {
                                continue;
                            }

                            Vector3f voxelNormal = dominantNormal(faceMask[nx][ny][nz]);

                            if (meshletNormal.dot(voxelNormal) < Math.cos(MESHLET_MAX_ANGLE)) {
                                continue;
                            }
                            if (cluster.size() >= MESHLET_MAX_SIZE) {
                                continue;
                            }

                            Block newVoxel = new Block(nx, ny, nz, faceMask[nx][ny][nz]);
                            cluster.add(newVoxel);
                            queue.offerLast(newVoxel);
                            visited[nx][ny][nz] = true;

                            float n = cluster.size();
                            meshletNormal = meshletNormal
                                    .mul((n - 1f) / n)
                                    .add(voxelNormal.mul(1f / n))
                                    .normalize();
                        }
                    }

                    MeshletComponent meshletComponent = new MeshletComponent(cluster);
                    meshletComponent.aabb = getAabbFromCluster(cluster);
                    meshletComponent.normal = meshletNormal;
                    meshletComponent.pass = pass;
                    meshletComponent.chunkPosX = chunkCluster.chunkX;
                    meshletComponent.chunkPosY = chunkCluster.chunkY;
                    meshletComponent.chunkPosZ = chunkCluster.chunkZ;
                    fillBlockInfo(chunkCluster, cluster, bufferBuilder);

                    commands.createEntity(meshletDestroyCallback, meshletCreateCallback, meshletComponent);
                }
            }
        }
    }

    void fillBlockInfo(ChunkCluster chunkCluster, List<Block> cluster, BufferBuilder bufferBuilder) {
        int originX = chunkCluster.chunkX * 16;
        int originY = chunkCluster.chunkY * 16;
        int originZ = chunkCluster.chunkZ * 16;
        for (Block block : cluster) {
            int worldY = originY + block.position.y;
            block.blockInfo = storage.get(blockMeshGenerator).genFullBlockInfo(
                    originX + block.position.x,
                    worldY,
                    originZ + block.position.z,
                    world,
                    chunkCluster.center.getBlockState(block.position.x, worldY, block.position.z), bufferBuilder);
        }
    }

    AABB getAabbFromCluster(List<Block> cluster) {
        int xMin = Integer.MAX_VALUE, yMin = Integer.MAX_VALUE, zMin = Integer.MAX_VALUE;
        int xMax = Integer.MIN_VALUE, yMax = Integer.MIN_VALUE, zMax = Integer.MIN_VALUE;

        for (Block block : cluster) {
            Vector3i pos = block.position;
            xMin = Math.min(xMin, pos.x);
            yMin = Math.min(yMin, pos.y);
            zMin = Math.min(zMin, pos.z);
            xMax = Math.max(xMax, pos.x);
            yMax = Math.max(yMax, pos.y);
            zMax = Math.max(zMax, pos.z);
        }

        return new AABB(xMin, yMin, zMin, xMax + 1, yMax + 1, zMax + 1);
    }
}
