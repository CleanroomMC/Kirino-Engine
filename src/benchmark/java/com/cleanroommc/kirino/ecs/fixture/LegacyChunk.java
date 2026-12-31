package com.cleanroommc.kirino.ecs.fixture;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.scan.CleanComponentSignature;

@CleanComponentSignature
public final class LegacyChunk implements CleanComponent {

    public int chunkPosX;
    public int chunkPosY;
    public int chunkPosZ;
    public boolean isDirty = true;
    public int lod = Integer.MAX_VALUE;
}
