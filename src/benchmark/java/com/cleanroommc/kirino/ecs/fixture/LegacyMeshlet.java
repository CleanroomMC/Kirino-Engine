package com.cleanroommc.kirino.ecs.fixture;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.cleanroommc.kirino.ecs.api.component.scan.CleanComponentSignature;
import com.cleanroommc.kirino.ecs.api.component.scan.CleanStructSignature;
import org.joml.Vector3f;
import org.joml.Vector3i;

@CleanComponentSignature
public final class LegacyMeshlet implements CleanComponent {

    @CleanStructSignature
    public static final class BlockInfo {

        public int xPlusFaceTexCoord0, xPlusFaceTexCoord1, xPlusFaceTexCoord2, xPlusFaceTexCoord3;
        public int xMinusFaceTexCoord0, xMinusFaceTexCoord1, xMinusFaceTexCoord2, xMinusFaceTexCoord3;
        public int yPlusFaceTexCoord0, yPlusFaceTexCoord1, yPlusFaceTexCoord2, yPlusFaceTexCoord3;
        public int yMinusFaceTexCoord0, yMinusFaceTexCoord1, yMinusFaceTexCoord2, yMinusFaceTexCoord3;
        public int zPlusFaceTexCoord0, zPlusFaceTexCoord1, zPlusFaceTexCoord2, zPlusFaceTexCoord3;
        public int zMinusFaceTexCoord0, zMinusFaceTexCoord1, zMinusFaceTexCoord2, zMinusFaceTexCoord3;
    }

    @CleanStructSignature
    public static final class Block {

        public Vector3i position = new Vector3i();
        public int faceMask = 63;
        public int positionAndFaceMask = 63;
        public BlockInfo blockInfo = new BlockInfo();
    }

    @CleanStructSignature
    public static final class AABB {

        public float xMin, yMin, zMin, xMax, yMax, zMax;
    }

    public AABB aabb = new AABB();
    public Vector3f normal = new Vector3f();

    public int meshletId = -1;

    public int pass;

    public int chunkPosX;

    public int chunkPosY;

    public int chunkPosZ;

    public int blockCount;

    @Packed(group = 1)
    public Block block0 = new Block();
    @Packed(group = 1)
    public Block block1 = new Block();
    @Packed(group = 1)
    public Block block2 = new Block();
    @Packed(group = 1)
    public Block block3 = new Block();
    @Packed(group = 1)
    public Block block4 = new Block();
    @Packed(group = 1)
    public Block block5 = new Block();
    @Packed(group = 1)
    public Block block6 = new Block();
    @Packed(group = 1)
    public Block block7 = new Block();

    @Packed(group = 2)
    public Block block8 = new Block();
    @Packed(group = 2)
    public Block block9 = new Block();
    @Packed(group = 2)
    public Block block10 = new Block();
    @Packed(group = 2)
    public Block block11 = new Block();
    @Packed(group = 2)
    public Block block12 = new Block();
    @Packed(group = 2)
    public Block block13 = new Block();
    @Packed(group = 2)
    public Block block14 = new Block();
    @Packed(group = 2)
    public Block block15 = new Block();

    @Packed(group = 3)
    public Block block16 = new Block();
    @Packed(group = 3)
    public Block block17 = new Block();
    @Packed(group = 3)
    public Block block18 = new Block();
    @Packed(group = 3)
    public Block block19 = new Block();
    @Packed(group = 3)
    public Block block20 = new Block();
    @Packed(group = 3)
    public Block block21 = new Block();
    @Packed(group = 3)
    public Block block22 = new Block();
    @Packed(group = 3)
    public Block block23 = new Block();

    @Packed(group = 4)
    public Block block24 = new Block();
    @Packed(group = 4)
    public Block block25 = new Block();
    @Packed(group = 4)
    public Block block26 = new Block();
    @Packed(group = 4)
    public Block block27 = new Block();
    @Packed(group = 4)
    public Block block28 = new Block();
    @Packed(group = 4)
    public Block block29 = new Block();
    @Packed(group = 4)
    public Block block30 = new Block();
    @Packed(group = 4)
    public Block block31 = new Block();
}
