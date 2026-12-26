package com.cleanroommc.kirino.engine.render.usage.task.job;

import com.cleanroommc.kirino.ecs.api.EntityCommands;
import com.cleanroommc.kirino.ecs.api.EntityQuery;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.job.JobDataQuery;
import com.cleanroommc.kirino.ecs.api.job.JobExternalDataQuery;
import com.cleanroommc.kirino.engine.render.usage.task.RenderJobDataKeys;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.MeshletComponent;
import com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.MeshletGpuWriterContext;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;

/**
 * Each worker owns one buffer view. Every slot contains a 32-byte header and
 * all 32 padded blocks, including those beyond the active block count.
 */
public class MeshletBufferWriteJob implements ParallelJob {

    @JobExternalDataQuery(RenderJobDataKeys.MESHLET_GPU_WRITER)
    MeshletGpuWriterContext meshletGpuWriterContext;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"meshletId"})
    PrimitiveArray meshletIdArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"blockCount"})
    PrimitiveArray blockCountArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosX"})
    PrimitiveArray chunkPosXArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosY"})
    PrimitiveArray chunkPosYArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"chunkPosZ"})
    PrimitiveArray chunkPosZArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"normal", "x"})
    PrimitiveArray normalXArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"normal", "y"})
    PrimitiveArray normalYArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"normal", "z"})
    PrimitiveArray normalZArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "positionAndFaceMask"})
    PrimitiveArray block0PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block0Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block0Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block0Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block0Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block0Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block0Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block0Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block0Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block0Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block0Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block0Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block0Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block0Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block0Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block0Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block0Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block0Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block0Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block0Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block0Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block0Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block0Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block0Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block0", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block0Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "positionAndFaceMask"})
    PrimitiveArray block1PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block1Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block1Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block1Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block1Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block1Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block1Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block1Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block1Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block1Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block1Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block1Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block1Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block1Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block1Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block1Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block1Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block1Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block1Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block1Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block1Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block1Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block1Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block1Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block1", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block1Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "positionAndFaceMask"})
    PrimitiveArray block2PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block2Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block2Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block2Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block2Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block2Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block2Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block2Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block2Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block2Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block2Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block2Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block2Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block2Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block2Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block2Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block2Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block2Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block2Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block2Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block2Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block2Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block2Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block2Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block2", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block2Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "positionAndFaceMask"})
    PrimitiveArray block3PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block3Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block3Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block3Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block3Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block3Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block3Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block3Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block3Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block3Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block3Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block3Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block3Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block3Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block3Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block3Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block3Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block3Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block3Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block3Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block3Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block3Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block3Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block3Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block3", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block3Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "positionAndFaceMask"})
    PrimitiveArray block4PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block4Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block4Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block4Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block4Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block4Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block4Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block4Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block4Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block4Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block4Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block4Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block4Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block4Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block4Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block4Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block4Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block4Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block4Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block4Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block4Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block4Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block4Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block4Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block4", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block4Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "positionAndFaceMask"})
    PrimitiveArray block5PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block5Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block5Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block5Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block5Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block5Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block5Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block5Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block5Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block5Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block5Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block5Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block5Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block5Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block5Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block5Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block5Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block5Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block5Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block5Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block5Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block5Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block5Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block5Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block5", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block5Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "positionAndFaceMask"})
    PrimitiveArray block6PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block6Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block6Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block6Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block6Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block6Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block6Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block6Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block6Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block6Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block6Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block6Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block6Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block6Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block6Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block6Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block6Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block6Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block6Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block6Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block6Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block6Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block6Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block6Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block6", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block6Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "positionAndFaceMask"})
    PrimitiveArray block7PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block7Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block7Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block7Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block7Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block7Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block7Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block7Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block7Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block7Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block7Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block7Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block7Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block7Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block7Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block7Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block7Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block7Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block7Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block7Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block7Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block7Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block7Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block7Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block7", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block7Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "positionAndFaceMask"})
    PrimitiveArray block8PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block8Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block8Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block8Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block8Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block8Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block8Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block8Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block8Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block8Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block8Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block8Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block8Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block8Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block8Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block8Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block8Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block8Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block8Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block8Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block8Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block8Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block8Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block8Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block8", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block8Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "positionAndFaceMask"})
    PrimitiveArray block9PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block9Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block9Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block9Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block9Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block9Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block9Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block9Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block9Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block9Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block9Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block9Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block9Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block9Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block9Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block9Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block9Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block9Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block9Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block9Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block9Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block9Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block9Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block9Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block9", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block9Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "positionAndFaceMask"})
    PrimitiveArray block10PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block10Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block10Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block10Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block10Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block10Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block10Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block10Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block10Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block10Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block10Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block10Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block10Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block10Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block10Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block10Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block10Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block10Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block10Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block10Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block10Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block10Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block10Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block10Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block10", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block10Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "positionAndFaceMask"})
    PrimitiveArray block11PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block11Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block11Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block11Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block11Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block11Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block11Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block11Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block11Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block11Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block11Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block11Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block11Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block11Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block11Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block11Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block11Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block11Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block11Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block11Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block11Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block11Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block11Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block11Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block11", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block11Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "positionAndFaceMask"})
    PrimitiveArray block12PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block12Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block12Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block12Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block12Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block12Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block12Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block12Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block12Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block12Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block12Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block12Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block12Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block12Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block12Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block12Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block12Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block12Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block12Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block12Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block12Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block12Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block12Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block12Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block12", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block12Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "positionAndFaceMask"})
    PrimitiveArray block13PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block13Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block13Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block13Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block13Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block13Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block13Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block13Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block13Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block13Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block13Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block13Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block13Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block13Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block13Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block13Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block13Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block13Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block13Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block13Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block13Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block13Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block13Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block13Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block13", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block13Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "positionAndFaceMask"})
    PrimitiveArray block14PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block14Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block14Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block14Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block14Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block14Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block14Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block14Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block14Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block14Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block14Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block14Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block14Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block14Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block14Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block14Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block14Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block14Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block14Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block14Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block14Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block14Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block14Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block14Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block14", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block14Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "positionAndFaceMask"})
    PrimitiveArray block15PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block15Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block15Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block15Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block15Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block15Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block15Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block15Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block15Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block15Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block15Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block15Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block15Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block15Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block15Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block15Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block15Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block15Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block15Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block15Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block15Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block15Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block15Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block15Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block15", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block15Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "positionAndFaceMask"})
    PrimitiveArray block16PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block16Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block16Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block16Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block16Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block16Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block16Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block16Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block16Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block16Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block16Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block16Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block16Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block16Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block16Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block16Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block16Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block16Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block16Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block16Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block16Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block16Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block16Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block16Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block16", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block16Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "positionAndFaceMask"})
    PrimitiveArray block17PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block17Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block17Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block17Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block17Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block17Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block17Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block17Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block17Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block17Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block17Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block17Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block17Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block17Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block17Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block17Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block17Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block17Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block17Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block17Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block17Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block17Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block17Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block17Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block17", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block17Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "positionAndFaceMask"})
    PrimitiveArray block18PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block18Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block18Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block18Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block18Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block18Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block18Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block18Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block18Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block18Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block18Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block18Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block18Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block18Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block18Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block18Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block18Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block18Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block18Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block18Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block18Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block18Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block18Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block18Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block18", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block18Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "positionAndFaceMask"})
    PrimitiveArray block19PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block19Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block19Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block19Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block19Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block19Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block19Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block19Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block19Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block19Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block19Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block19Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block19Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block19Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block19Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block19Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block19Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block19Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block19Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block19Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block19Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block19Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block19Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block19Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block19", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block19Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "positionAndFaceMask"})
    PrimitiveArray block20PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block20Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block20Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block20Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block20Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block20Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block20Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block20Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block20Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block20Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block20Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block20Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block20Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block20Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block20Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block20Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block20Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block20Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block20Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block20Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block20Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block20Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block20Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block20Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block20", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block20Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "positionAndFaceMask"})
    PrimitiveArray block21PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block21Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block21Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block21Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block21Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block21Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block21Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block21Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block21Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block21Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block21Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block21Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block21Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block21Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block21Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block21Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block21Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block21Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block21Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block21Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block21Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block21Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block21Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block21Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block21", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block21Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "positionAndFaceMask"})
    PrimitiveArray block22PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block22Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block22Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block22Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block22Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block22Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block22Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block22Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block22Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block22Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block22Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block22Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block22Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block22Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block22Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block22Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block22Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block22Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block22Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block22Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block22Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block22Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block22Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block22Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block22", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block22Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "positionAndFaceMask"})
    PrimitiveArray block23PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block23Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block23Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block23Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block23Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block23Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block23Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block23Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block23Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block23Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block23Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block23Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block23Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block23Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block23Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block23Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block23Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block23Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block23Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block23Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block23Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block23Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block23Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block23Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block23", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block23Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "positionAndFaceMask"})
    PrimitiveArray block24PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block24Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block24Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block24Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block24Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block24Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block24Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block24Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block24Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block24Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block24Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block24Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block24Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block24Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block24Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block24Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block24Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block24Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block24Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block24Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block24Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block24Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block24Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block24Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block24", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block24Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "positionAndFaceMask"})
    PrimitiveArray block25PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block25Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block25Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block25Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block25Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block25Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block25Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block25Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block25Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block25Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block25Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block25Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block25Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block25Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block25Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block25Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block25Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block25Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block25Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block25Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block25Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block25Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block25Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block25Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block25", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block25Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "positionAndFaceMask"})
    PrimitiveArray block26PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block26Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block26Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block26Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block26Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block26Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block26Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block26Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block26Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block26Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block26Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block26Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block26Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block26Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block26Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block26Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block26Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block26Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block26Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block26Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block26Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block26Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block26Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block26Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block26", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block26Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "positionAndFaceMask"})
    PrimitiveArray block27PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block27Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block27Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block27Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block27Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block27Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block27Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block27Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block27Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block27Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block27Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block27Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block27Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block27Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block27Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block27Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block27Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block27Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block27Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block27Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block27Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block27Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block27Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block27Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block27", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block27Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "positionAndFaceMask"})
    PrimitiveArray block28PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block28Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block28Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block28Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block28Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block28Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block28Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block28Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block28Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block28Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block28Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block28Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block28Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block28Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block28Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block28Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block28Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block28Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block28Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block28Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block28Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block28Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block28Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block28Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block28", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block28Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "positionAndFaceMask"})
    PrimitiveArray block29PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block29Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block29Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block29Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block29Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block29Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block29Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block29Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block29Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block29Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block29Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block29Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block29Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block29Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block29Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block29Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block29Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block29Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block29Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block29Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block29Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block29Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block29Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block29Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block29", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block29Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "positionAndFaceMask"})
    PrimitiveArray block30PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block30Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block30Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block30Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block30Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block30Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block30Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block30Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block30Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block30Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block30Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block30Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block30Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block30Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block30Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block30Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block30Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block30Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block30Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block30Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block30Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block30Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block30Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block30Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block30", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block30Zm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "positionAndFaceMask"})
    PrimitiveArray block31PfArray;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xPlusFaceTexCoord0"})
    PrimitiveArray block31Xp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xPlusFaceTexCoord1"})
    PrimitiveArray block31Xp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xPlusFaceTexCoord2"})
    PrimitiveArray block31Xp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xPlusFaceTexCoord3"})
    PrimitiveArray block31Xp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xMinusFaceTexCoord0"})
    PrimitiveArray block31Xm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xMinusFaceTexCoord1"})
    PrimitiveArray block31Xm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xMinusFaceTexCoord2"})
    PrimitiveArray block31Xm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "xMinusFaceTexCoord3"})
    PrimitiveArray block31Xm3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yPlusFaceTexCoord0"})
    PrimitiveArray block31Yp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yPlusFaceTexCoord1"})
    PrimitiveArray block31Yp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yPlusFaceTexCoord2"})
    PrimitiveArray block31Yp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yPlusFaceTexCoord3"})
    PrimitiveArray block31Yp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yMinusFaceTexCoord0"})
    PrimitiveArray block31Ym0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yMinusFaceTexCoord1"})
    PrimitiveArray block31Ym1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yMinusFaceTexCoord2"})
    PrimitiveArray block31Ym2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "yMinusFaceTexCoord3"})
    PrimitiveArray block31Ym3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zPlusFaceTexCoord0"})
    PrimitiveArray block31Zp0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zPlusFaceTexCoord1"})
    PrimitiveArray block31Zp1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zPlusFaceTexCoord2"})
    PrimitiveArray block31Zp2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zPlusFaceTexCoord3"})
    PrimitiveArray block31Zp3Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zMinusFaceTexCoord0"})
    PrimitiveArray block31Zm0Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zMinusFaceTexCoord1"})
    PrimitiveArray block31Zm1Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zMinusFaceTexCoord2"})
    PrimitiveArray block31Zm2Array;

    @JobDataQuery(componentClass = MeshletComponent.class, fieldAccessChain = {"block31", "blockInfo", "zMinusFaceTexCoord3"})
    PrimitiveArray block31Zm3Array;

    @Nullable
    private ByteBuffer byteBuffer;

    @Override
    public void execute(@NonNull EntityCommands commands, int index, int entityID, int threadOrdinal) {
        int meshletId = meshletIdArray.getInt(index);
        if (meshletId == -1) {
            return;
        }

        ByteBuffer target = byteBuffer;
        if (target == null) {
            target = meshletGpuWriterContext.getNewByteBufferView();
            byteBuffer = target;
        }

        target.position(meshletGpuWriterContext.getByteBufferPosition(meshletId));
        writeHeader(target, index);
        writeBlocks0To7(target, index);
        writeBlocks8To15(target, index);
        writeBlocks16To23(target, index);
        writeBlocks24To31(target, index);
    }

    private void writeHeader(ByteBuffer target, int index) {
        target.putFloat(normalXArray.getFloat(index));
        target.putFloat(normalYArray.getFloat(index));
        target.putFloat(normalZArray.getFloat(index));
        target.putFloat(0f);
        target.putInt(chunkPosXArray.getInt(index));
        target.putInt(chunkPosYArray.getInt(index));
        target.putInt(chunkPosZArray.getInt(index));
        target.putInt(blockCountArray.getInt(index));
    }

    private void writeBlocks0To7(ByteBuffer target, int index) {
        writeFace(target, index, block0Xp0Array, block0Xp1Array, block0Xp2Array, block0Xp3Array);
        writeFace(target, index, block0Xm0Array, block0Xm1Array, block0Xm2Array, block0Xm3Array);
        writeFace(target, index, block0Yp0Array, block0Yp1Array, block0Yp2Array, block0Yp3Array);
        writeFace(target, index, block0Ym0Array, block0Ym1Array, block0Ym2Array, block0Ym3Array);
        writeFace(target, index, block0Zp0Array, block0Zp1Array, block0Zp2Array, block0Zp3Array);
        writeFace(target, index, block0Zm0Array, block0Zm1Array, block0Zm2Array, block0Zm3Array);
        writePositionAndFaceMask(target, block0PfArray.getInt(index));

        writeFace(target, index, block1Xp0Array, block1Xp1Array, block1Xp2Array, block1Xp3Array);
        writeFace(target, index, block1Xm0Array, block1Xm1Array, block1Xm2Array, block1Xm3Array);
        writeFace(target, index, block1Yp0Array, block1Yp1Array, block1Yp2Array, block1Yp3Array);
        writeFace(target, index, block1Ym0Array, block1Ym1Array, block1Ym2Array, block1Ym3Array);
        writeFace(target, index, block1Zp0Array, block1Zp1Array, block1Zp2Array, block1Zp3Array);
        writeFace(target, index, block1Zm0Array, block1Zm1Array, block1Zm2Array, block1Zm3Array);
        writePositionAndFaceMask(target, block1PfArray.getInt(index));

        writeFace(target, index, block2Xp0Array, block2Xp1Array, block2Xp2Array, block2Xp3Array);
        writeFace(target, index, block2Xm0Array, block2Xm1Array, block2Xm2Array, block2Xm3Array);
        writeFace(target, index, block2Yp0Array, block2Yp1Array, block2Yp2Array, block2Yp3Array);
        writeFace(target, index, block2Ym0Array, block2Ym1Array, block2Ym2Array, block2Ym3Array);
        writeFace(target, index, block2Zp0Array, block2Zp1Array, block2Zp2Array, block2Zp3Array);
        writeFace(target, index, block2Zm0Array, block2Zm1Array, block2Zm2Array, block2Zm3Array);
        writePositionAndFaceMask(target, block2PfArray.getInt(index));

        writeFace(target, index, block3Xp0Array, block3Xp1Array, block3Xp2Array, block3Xp3Array);
        writeFace(target, index, block3Xm0Array, block3Xm1Array, block3Xm2Array, block3Xm3Array);
        writeFace(target, index, block3Yp0Array, block3Yp1Array, block3Yp2Array, block3Yp3Array);
        writeFace(target, index, block3Ym0Array, block3Ym1Array, block3Ym2Array, block3Ym3Array);
        writeFace(target, index, block3Zp0Array, block3Zp1Array, block3Zp2Array, block3Zp3Array);
        writeFace(target, index, block3Zm0Array, block3Zm1Array, block3Zm2Array, block3Zm3Array);
        writePositionAndFaceMask(target, block3PfArray.getInt(index));

        writeFace(target, index, block4Xp0Array, block4Xp1Array, block4Xp2Array, block4Xp3Array);
        writeFace(target, index, block4Xm0Array, block4Xm1Array, block4Xm2Array, block4Xm3Array);
        writeFace(target, index, block4Yp0Array, block4Yp1Array, block4Yp2Array, block4Yp3Array);
        writeFace(target, index, block4Ym0Array, block4Ym1Array, block4Ym2Array, block4Ym3Array);
        writeFace(target, index, block4Zp0Array, block4Zp1Array, block4Zp2Array, block4Zp3Array);
        writeFace(target, index, block4Zm0Array, block4Zm1Array, block4Zm2Array, block4Zm3Array);
        writePositionAndFaceMask(target, block4PfArray.getInt(index));

        writeFace(target, index, block5Xp0Array, block5Xp1Array, block5Xp2Array, block5Xp3Array);
        writeFace(target, index, block5Xm0Array, block5Xm1Array, block5Xm2Array, block5Xm3Array);
        writeFace(target, index, block5Yp0Array, block5Yp1Array, block5Yp2Array, block5Yp3Array);
        writeFace(target, index, block5Ym0Array, block5Ym1Array, block5Ym2Array, block5Ym3Array);
        writeFace(target, index, block5Zp0Array, block5Zp1Array, block5Zp2Array, block5Zp3Array);
        writeFace(target, index, block5Zm0Array, block5Zm1Array, block5Zm2Array, block5Zm3Array);
        writePositionAndFaceMask(target, block5PfArray.getInt(index));

        writeFace(target, index, block6Xp0Array, block6Xp1Array, block6Xp2Array, block6Xp3Array);
        writeFace(target, index, block6Xm0Array, block6Xm1Array, block6Xm2Array, block6Xm3Array);
        writeFace(target, index, block6Yp0Array, block6Yp1Array, block6Yp2Array, block6Yp3Array);
        writeFace(target, index, block6Ym0Array, block6Ym1Array, block6Ym2Array, block6Ym3Array);
        writeFace(target, index, block6Zp0Array, block6Zp1Array, block6Zp2Array, block6Zp3Array);
        writeFace(target, index, block6Zm0Array, block6Zm1Array, block6Zm2Array, block6Zm3Array);
        writePositionAndFaceMask(target, block6PfArray.getInt(index));

        writeFace(target, index, block7Xp0Array, block7Xp1Array, block7Xp2Array, block7Xp3Array);
        writeFace(target, index, block7Xm0Array, block7Xm1Array, block7Xm2Array, block7Xm3Array);
        writeFace(target, index, block7Yp0Array, block7Yp1Array, block7Yp2Array, block7Yp3Array);
        writeFace(target, index, block7Ym0Array, block7Ym1Array, block7Ym2Array, block7Ym3Array);
        writeFace(target, index, block7Zp0Array, block7Zp1Array, block7Zp2Array, block7Zp3Array);
        writeFace(target, index, block7Zm0Array, block7Zm1Array, block7Zm2Array, block7Zm3Array);
        writePositionAndFaceMask(target, block7PfArray.getInt(index));
    }

    private void writeBlocks8To15(ByteBuffer target, int index) {
        writeFace(target, index, block8Xp0Array, block8Xp1Array, block8Xp2Array, block8Xp3Array);
        writeFace(target, index, block8Xm0Array, block8Xm1Array, block8Xm2Array, block8Xm3Array);
        writeFace(target, index, block8Yp0Array, block8Yp1Array, block8Yp2Array, block8Yp3Array);
        writeFace(target, index, block8Ym0Array, block8Ym1Array, block8Ym2Array, block8Ym3Array);
        writeFace(target, index, block8Zp0Array, block8Zp1Array, block8Zp2Array, block8Zp3Array);
        writeFace(target, index, block8Zm0Array, block8Zm1Array, block8Zm2Array, block8Zm3Array);
        writePositionAndFaceMask(target, block8PfArray.getInt(index));

        writeFace(target, index, block9Xp0Array, block9Xp1Array, block9Xp2Array, block9Xp3Array);
        writeFace(target, index, block9Xm0Array, block9Xm1Array, block9Xm2Array, block9Xm3Array);
        writeFace(target, index, block9Yp0Array, block9Yp1Array, block9Yp2Array, block9Yp3Array);
        writeFace(target, index, block9Ym0Array, block9Ym1Array, block9Ym2Array, block9Ym3Array);
        writeFace(target, index, block9Zp0Array, block9Zp1Array, block9Zp2Array, block9Zp3Array);
        writeFace(target, index, block9Zm0Array, block9Zm1Array, block9Zm2Array, block9Zm3Array);
        writePositionAndFaceMask(target, block9PfArray.getInt(index));

        writeFace(target, index, block10Xp0Array, block10Xp1Array, block10Xp2Array, block10Xp3Array);
        writeFace(target, index, block10Xm0Array, block10Xm1Array, block10Xm2Array, block10Xm3Array);
        writeFace(target, index, block10Yp0Array, block10Yp1Array, block10Yp2Array, block10Yp3Array);
        writeFace(target, index, block10Ym0Array, block10Ym1Array, block10Ym2Array, block10Ym3Array);
        writeFace(target, index, block10Zp0Array, block10Zp1Array, block10Zp2Array, block10Zp3Array);
        writeFace(target, index, block10Zm0Array, block10Zm1Array, block10Zm2Array, block10Zm3Array);
        writePositionAndFaceMask(target, block10PfArray.getInt(index));

        writeFace(target, index, block11Xp0Array, block11Xp1Array, block11Xp2Array, block11Xp3Array);
        writeFace(target, index, block11Xm0Array, block11Xm1Array, block11Xm2Array, block11Xm3Array);
        writeFace(target, index, block11Yp0Array, block11Yp1Array, block11Yp2Array, block11Yp3Array);
        writeFace(target, index, block11Ym0Array, block11Ym1Array, block11Ym2Array, block11Ym3Array);
        writeFace(target, index, block11Zp0Array, block11Zp1Array, block11Zp2Array, block11Zp3Array);
        writeFace(target, index, block11Zm0Array, block11Zm1Array, block11Zm2Array, block11Zm3Array);
        writePositionAndFaceMask(target, block11PfArray.getInt(index));

        writeFace(target, index, block12Xp0Array, block12Xp1Array, block12Xp2Array, block12Xp3Array);
        writeFace(target, index, block12Xm0Array, block12Xm1Array, block12Xm2Array, block12Xm3Array);
        writeFace(target, index, block12Yp0Array, block12Yp1Array, block12Yp2Array, block12Yp3Array);
        writeFace(target, index, block12Ym0Array, block12Ym1Array, block12Ym2Array, block12Ym3Array);
        writeFace(target, index, block12Zp0Array, block12Zp1Array, block12Zp2Array, block12Zp3Array);
        writeFace(target, index, block12Zm0Array, block12Zm1Array, block12Zm2Array, block12Zm3Array);
        writePositionAndFaceMask(target, block12PfArray.getInt(index));

        writeFace(target, index, block13Xp0Array, block13Xp1Array, block13Xp2Array, block13Xp3Array);
        writeFace(target, index, block13Xm0Array, block13Xm1Array, block13Xm2Array, block13Xm3Array);
        writeFace(target, index, block13Yp0Array, block13Yp1Array, block13Yp2Array, block13Yp3Array);
        writeFace(target, index, block13Ym0Array, block13Ym1Array, block13Ym2Array, block13Ym3Array);
        writeFace(target, index, block13Zp0Array, block13Zp1Array, block13Zp2Array, block13Zp3Array);
        writeFace(target, index, block13Zm0Array, block13Zm1Array, block13Zm2Array, block13Zm3Array);
        writePositionAndFaceMask(target, block13PfArray.getInt(index));

        writeFace(target, index, block14Xp0Array, block14Xp1Array, block14Xp2Array, block14Xp3Array);
        writeFace(target, index, block14Xm0Array, block14Xm1Array, block14Xm2Array, block14Xm3Array);
        writeFace(target, index, block14Yp0Array, block14Yp1Array, block14Yp2Array, block14Yp3Array);
        writeFace(target, index, block14Ym0Array, block14Ym1Array, block14Ym2Array, block14Ym3Array);
        writeFace(target, index, block14Zp0Array, block14Zp1Array, block14Zp2Array, block14Zp3Array);
        writeFace(target, index, block14Zm0Array, block14Zm1Array, block14Zm2Array, block14Zm3Array);
        writePositionAndFaceMask(target, block14PfArray.getInt(index));

        writeFace(target, index, block15Xp0Array, block15Xp1Array, block15Xp2Array, block15Xp3Array);
        writeFace(target, index, block15Xm0Array, block15Xm1Array, block15Xm2Array, block15Xm3Array);
        writeFace(target, index, block15Yp0Array, block15Yp1Array, block15Yp2Array, block15Yp3Array);
        writeFace(target, index, block15Ym0Array, block15Ym1Array, block15Ym2Array, block15Ym3Array);
        writeFace(target, index, block15Zp0Array, block15Zp1Array, block15Zp2Array, block15Zp3Array);
        writeFace(target, index, block15Zm0Array, block15Zm1Array, block15Zm2Array, block15Zm3Array);
        writePositionAndFaceMask(target, block15PfArray.getInt(index));
    }

    private void writeBlocks16To23(ByteBuffer target, int index) {
        writeFace(target, index, block16Xp0Array, block16Xp1Array, block16Xp2Array, block16Xp3Array);
        writeFace(target, index, block16Xm0Array, block16Xm1Array, block16Xm2Array, block16Xm3Array);
        writeFace(target, index, block16Yp0Array, block16Yp1Array, block16Yp2Array, block16Yp3Array);
        writeFace(target, index, block16Ym0Array, block16Ym1Array, block16Ym2Array, block16Ym3Array);
        writeFace(target, index, block16Zp0Array, block16Zp1Array, block16Zp2Array, block16Zp3Array);
        writeFace(target, index, block16Zm0Array, block16Zm1Array, block16Zm2Array, block16Zm3Array);
        writePositionAndFaceMask(target, block16PfArray.getInt(index));

        writeFace(target, index, block17Xp0Array, block17Xp1Array, block17Xp2Array, block17Xp3Array);
        writeFace(target, index, block17Xm0Array, block17Xm1Array, block17Xm2Array, block17Xm3Array);
        writeFace(target, index, block17Yp0Array, block17Yp1Array, block17Yp2Array, block17Yp3Array);
        writeFace(target, index, block17Ym0Array, block17Ym1Array, block17Ym2Array, block17Ym3Array);
        writeFace(target, index, block17Zp0Array, block17Zp1Array, block17Zp2Array, block17Zp3Array);
        writeFace(target, index, block17Zm0Array, block17Zm1Array, block17Zm2Array, block17Zm3Array);
        writePositionAndFaceMask(target, block17PfArray.getInt(index));

        writeFace(target, index, block18Xp0Array, block18Xp1Array, block18Xp2Array, block18Xp3Array);
        writeFace(target, index, block18Xm0Array, block18Xm1Array, block18Xm2Array, block18Xm3Array);
        writeFace(target, index, block18Yp0Array, block18Yp1Array, block18Yp2Array, block18Yp3Array);
        writeFace(target, index, block18Ym0Array, block18Ym1Array, block18Ym2Array, block18Ym3Array);
        writeFace(target, index, block18Zp0Array, block18Zp1Array, block18Zp2Array, block18Zp3Array);
        writeFace(target, index, block18Zm0Array, block18Zm1Array, block18Zm2Array, block18Zm3Array);
        writePositionAndFaceMask(target, block18PfArray.getInt(index));

        writeFace(target, index, block19Xp0Array, block19Xp1Array, block19Xp2Array, block19Xp3Array);
        writeFace(target, index, block19Xm0Array, block19Xm1Array, block19Xm2Array, block19Xm3Array);
        writeFace(target, index, block19Yp0Array, block19Yp1Array, block19Yp2Array, block19Yp3Array);
        writeFace(target, index, block19Ym0Array, block19Ym1Array, block19Ym2Array, block19Ym3Array);
        writeFace(target, index, block19Zp0Array, block19Zp1Array, block19Zp2Array, block19Zp3Array);
        writeFace(target, index, block19Zm0Array, block19Zm1Array, block19Zm2Array, block19Zm3Array);
        writePositionAndFaceMask(target, block19PfArray.getInt(index));

        writeFace(target, index, block20Xp0Array, block20Xp1Array, block20Xp2Array, block20Xp3Array);
        writeFace(target, index, block20Xm0Array, block20Xm1Array, block20Xm2Array, block20Xm3Array);
        writeFace(target, index, block20Yp0Array, block20Yp1Array, block20Yp2Array, block20Yp3Array);
        writeFace(target, index, block20Ym0Array, block20Ym1Array, block20Ym2Array, block20Ym3Array);
        writeFace(target, index, block20Zp0Array, block20Zp1Array, block20Zp2Array, block20Zp3Array);
        writeFace(target, index, block20Zm0Array, block20Zm1Array, block20Zm2Array, block20Zm3Array);
        writePositionAndFaceMask(target, block20PfArray.getInt(index));

        writeFace(target, index, block21Xp0Array, block21Xp1Array, block21Xp2Array, block21Xp3Array);
        writeFace(target, index, block21Xm0Array, block21Xm1Array, block21Xm2Array, block21Xm3Array);
        writeFace(target, index, block21Yp0Array, block21Yp1Array, block21Yp2Array, block21Yp3Array);
        writeFace(target, index, block21Ym0Array, block21Ym1Array, block21Ym2Array, block21Ym3Array);
        writeFace(target, index, block21Zp0Array, block21Zp1Array, block21Zp2Array, block21Zp3Array);
        writeFace(target, index, block21Zm0Array, block21Zm1Array, block21Zm2Array, block21Zm3Array);
        writePositionAndFaceMask(target, block21PfArray.getInt(index));

        writeFace(target, index, block22Xp0Array, block22Xp1Array, block22Xp2Array, block22Xp3Array);
        writeFace(target, index, block22Xm0Array, block22Xm1Array, block22Xm2Array, block22Xm3Array);
        writeFace(target, index, block22Yp0Array, block22Yp1Array, block22Yp2Array, block22Yp3Array);
        writeFace(target, index, block22Ym0Array, block22Ym1Array, block22Ym2Array, block22Ym3Array);
        writeFace(target, index, block22Zp0Array, block22Zp1Array, block22Zp2Array, block22Zp3Array);
        writeFace(target, index, block22Zm0Array, block22Zm1Array, block22Zm2Array, block22Zm3Array);
        writePositionAndFaceMask(target, block22PfArray.getInt(index));

        writeFace(target, index, block23Xp0Array, block23Xp1Array, block23Xp2Array, block23Xp3Array);
        writeFace(target, index, block23Xm0Array, block23Xm1Array, block23Xm2Array, block23Xm3Array);
        writeFace(target, index, block23Yp0Array, block23Yp1Array, block23Yp2Array, block23Yp3Array);
        writeFace(target, index, block23Ym0Array, block23Ym1Array, block23Ym2Array, block23Ym3Array);
        writeFace(target, index, block23Zp0Array, block23Zp1Array, block23Zp2Array, block23Zp3Array);
        writeFace(target, index, block23Zm0Array, block23Zm1Array, block23Zm2Array, block23Zm3Array);
        writePositionAndFaceMask(target, block23PfArray.getInt(index));
    }

    private void writeBlocks24To31(ByteBuffer target, int index) {
        writeFace(target, index, block24Xp0Array, block24Xp1Array, block24Xp2Array, block24Xp3Array);
        writeFace(target, index, block24Xm0Array, block24Xm1Array, block24Xm2Array, block24Xm3Array);
        writeFace(target, index, block24Yp0Array, block24Yp1Array, block24Yp2Array, block24Yp3Array);
        writeFace(target, index, block24Ym0Array, block24Ym1Array, block24Ym2Array, block24Ym3Array);
        writeFace(target, index, block24Zp0Array, block24Zp1Array, block24Zp2Array, block24Zp3Array);
        writeFace(target, index, block24Zm0Array, block24Zm1Array, block24Zm2Array, block24Zm3Array);
        writePositionAndFaceMask(target, block24PfArray.getInt(index));

        writeFace(target, index, block25Xp0Array, block25Xp1Array, block25Xp2Array, block25Xp3Array);
        writeFace(target, index, block25Xm0Array, block25Xm1Array, block25Xm2Array, block25Xm3Array);
        writeFace(target, index, block25Yp0Array, block25Yp1Array, block25Yp2Array, block25Yp3Array);
        writeFace(target, index, block25Ym0Array, block25Ym1Array, block25Ym2Array, block25Ym3Array);
        writeFace(target, index, block25Zp0Array, block25Zp1Array, block25Zp2Array, block25Zp3Array);
        writeFace(target, index, block25Zm0Array, block25Zm1Array, block25Zm2Array, block25Zm3Array);
        writePositionAndFaceMask(target, block25PfArray.getInt(index));

        writeFace(target, index, block26Xp0Array, block26Xp1Array, block26Xp2Array, block26Xp3Array);
        writeFace(target, index, block26Xm0Array, block26Xm1Array, block26Xm2Array, block26Xm3Array);
        writeFace(target, index, block26Yp0Array, block26Yp1Array, block26Yp2Array, block26Yp3Array);
        writeFace(target, index, block26Ym0Array, block26Ym1Array, block26Ym2Array, block26Ym3Array);
        writeFace(target, index, block26Zp0Array, block26Zp1Array, block26Zp2Array, block26Zp3Array);
        writeFace(target, index, block26Zm0Array, block26Zm1Array, block26Zm2Array, block26Zm3Array);
        writePositionAndFaceMask(target, block26PfArray.getInt(index));

        writeFace(target, index, block27Xp0Array, block27Xp1Array, block27Xp2Array, block27Xp3Array);
        writeFace(target, index, block27Xm0Array, block27Xm1Array, block27Xm2Array, block27Xm3Array);
        writeFace(target, index, block27Yp0Array, block27Yp1Array, block27Yp2Array, block27Yp3Array);
        writeFace(target, index, block27Ym0Array, block27Ym1Array, block27Ym2Array, block27Ym3Array);
        writeFace(target, index, block27Zp0Array, block27Zp1Array, block27Zp2Array, block27Zp3Array);
        writeFace(target, index, block27Zm0Array, block27Zm1Array, block27Zm2Array, block27Zm3Array);
        writePositionAndFaceMask(target, block27PfArray.getInt(index));

        writeFace(target, index, block28Xp0Array, block28Xp1Array, block28Xp2Array, block28Xp3Array);
        writeFace(target, index, block28Xm0Array, block28Xm1Array, block28Xm2Array, block28Xm3Array);
        writeFace(target, index, block28Yp0Array, block28Yp1Array, block28Yp2Array, block28Yp3Array);
        writeFace(target, index, block28Ym0Array, block28Ym1Array, block28Ym2Array, block28Ym3Array);
        writeFace(target, index, block28Zp0Array, block28Zp1Array, block28Zp2Array, block28Zp3Array);
        writeFace(target, index, block28Zm0Array, block28Zm1Array, block28Zm2Array, block28Zm3Array);
        writePositionAndFaceMask(target, block28PfArray.getInt(index));

        writeFace(target, index, block29Xp0Array, block29Xp1Array, block29Xp2Array, block29Xp3Array);
        writeFace(target, index, block29Xm0Array, block29Xm1Array, block29Xm2Array, block29Xm3Array);
        writeFace(target, index, block29Yp0Array, block29Yp1Array, block29Yp2Array, block29Yp3Array);
        writeFace(target, index, block29Ym0Array, block29Ym1Array, block29Ym2Array, block29Ym3Array);
        writeFace(target, index, block29Zp0Array, block29Zp1Array, block29Zp2Array, block29Zp3Array);
        writeFace(target, index, block29Zm0Array, block29Zm1Array, block29Zm2Array, block29Zm3Array);
        writePositionAndFaceMask(target, block29PfArray.getInt(index));

        writeFace(target, index, block30Xp0Array, block30Xp1Array, block30Xp2Array, block30Xp3Array);
        writeFace(target, index, block30Xm0Array, block30Xm1Array, block30Xm2Array, block30Xm3Array);
        writeFace(target, index, block30Yp0Array, block30Yp1Array, block30Yp2Array, block30Yp3Array);
        writeFace(target, index, block30Ym0Array, block30Ym1Array, block30Ym2Array, block30Ym3Array);
        writeFace(target, index, block30Zp0Array, block30Zp1Array, block30Zp2Array, block30Zp3Array);
        writeFace(target, index, block30Zm0Array, block30Zm1Array, block30Zm2Array, block30Zm3Array);
        writePositionAndFaceMask(target, block30PfArray.getInt(index));

        writeFace(target, index, block31Xp0Array, block31Xp1Array, block31Xp2Array, block31Xp3Array);
        writeFace(target, index, block31Xm0Array, block31Xm1Array, block31Xm2Array, block31Xm3Array);
        writeFace(target, index, block31Yp0Array, block31Yp1Array, block31Yp2Array, block31Yp3Array);
        writeFace(target, index, block31Ym0Array, block31Ym1Array, block31Ym2Array, block31Ym3Array);
        writeFace(target, index, block31Zp0Array, block31Zp1Array, block31Zp2Array, block31Zp3Array);
        writeFace(target, index, block31Zm0Array, block31Zm1Array, block31Zm2Array, block31Zm3Array);
        writePositionAndFaceMask(target, block31PfArray.getInt(index));
    }

    private static void writeFace(
            ByteBuffer target,
            int index,
            PrimitiveArray uv0,
            PrimitiveArray uv1,
            PrimitiveArray uv2,
            PrimitiveArray uv3) {

        target.putInt(uv0.getInt(index));
        target.putInt(uv1.getInt(index));
        target.putInt(uv2.getInt(index));
        target.putInt(uv3.getInt(index));
    }

    private static void writePositionAndFaceMask(ByteBuffer target, int positionAndFaceMask) {
        target.putInt(positionAndFaceMask);
        target.putInt(0);
        target.putInt(0);
        target.putInt(0);
    }

    @Override
    public void query(@NonNull EntityQuery entityQuery) {
        entityQuery.with(MeshletComponent.class);
    }

    @Override
    public int estimateWorkload(int index) {
        return 32 * 2;
    }
}
