package com.cleanroommc.kirino.engine.render.core.pipeline;

import com.cleanroommc.kirino.engine.render.core.pipeline.state.BlendState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.DepthState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.PipelineStateObject;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.RasterState;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL45;

public final class PSOPresets {

    private static final BlendState NO_BLEND = new BlendState(
            false,
            false,
            0,
            0,
            0,
            0,
            0,
            0,
            0b1111);

    private static final BlendState ALPHA_BLEND = new BlendState(
            true,
            true,
            GL11.GL_SRC_ALPHA,
            GL11.GL_ONE_MINUS_SRC_ALPHA,
            GL11.GL_ONE,
            GL11.GL_ONE_MINUS_SRC_ALPHA,
            GL14.GL_FUNC_ADD,
            GL14.GL_FUNC_ADD,
            0b1111);

    private static final DepthState NO_DEPTH = new DepthState(
            false,
            false,
            0);

    private static final DepthState TERRAIN_DEPTH = new DepthState(
            true,
            true,
            GL11.GL_LEQUAL);

    private static final DepthState VISIBILITY_DEPTH = new DepthState(
            true,
            true,
            GL11.GL_GEQUAL,
            GL45.GL_ZERO_TO_ONE);

    private static final RasterState NO_CULL = new RasterState(
            false,
            0, GL11.GL_CCW,
            false,
            0f,
            0f,
            GL11.GL_FILL);

    private static final RasterState CULL_BACK = new RasterState(
            true,
            GL11.GL_BACK,
            GL11.GL_CCW,
            false,
            0f,
            0f,
            GL11.GL_FILL);

    private PSOPresets() {
    }

    @NonNull
    public static PipelineStateObject createGuiPSO(@NonNull ResourceSlot<ShaderProgram> shaderProgram) {
        Preconditions.checkNotNull(shaderProgram);

        return new PipelineStateObject(ALPHA_BLEND, NO_DEPTH, NO_CULL, shaderProgram);
    }

    @NonNull
    public static PipelineStateObject createScreenOverwritePSO(@NonNull ResourceSlot<ShaderProgram> shaderProgram) {
        Preconditions.checkNotNull(shaderProgram);

        return new PipelineStateObject(NO_BLEND, NO_DEPTH, NO_CULL, shaderProgram);
    }

    @NonNull
    public static PipelineStateObject createVisibilityPSO(@NonNull ResourceSlot<ShaderProgram> shaderProgram) {
        Preconditions.checkNotNull(shaderProgram);

        return new PipelineStateObject(NO_BLEND, VISIBILITY_DEPTH, CULL_BACK, shaderProgram);
    }

    @NonNull
    public static PipelineStateObject createTerrainPSO(@NonNull ResourceSlot<ShaderProgram> shaderProgram, boolean translucent) {
        Preconditions.checkNotNull(shaderProgram);

        return new PipelineStateObject(translucent ? ALPHA_BLEND : NO_BLEND, TERRAIN_DEPTH, NO_CULL, shaderProgram);
    }
}
