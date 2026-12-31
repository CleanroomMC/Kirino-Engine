package com.cleanroommc.kirino.engine.render.core.pipeline.state;

import com.google.common.base.Preconditions;
import org.lwjgl.opengl.GL45;

public record DepthState(
        boolean depthTest,
        boolean depthWrite,
        int depthFunc,
        int clipDepthMode) {

    public DepthState(boolean depthTest, boolean depthWrite, int depthFunc) {
        this(depthTest, depthWrite, depthFunc, GL45.GL_NEGATIVE_ONE_TO_ONE);
    }

    public DepthState {
        boolean validMode = clipDepthMode == GL45.GL_NEGATIVE_ONE_TO_ONE || clipDepthMode == GL45.GL_ZERO_TO_ONE;
        Preconditions.checkArgument(validMode, "Unsupported clip depth mode %s.", clipDepthMode);
    }
}
