package com.cleanroommc.kirino.engine.render.usage.minecraft;

import com.cleanroommc.kirino.engine.FramePhase;
import com.cleanroommc.kirino.engine.render.core.pipeline.PipelineBinding;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.BlendState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.DepthState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.RasterState;
import com.cleanroommc.kirino.engine.semantic.KnowledgeCheckpoint;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.google.common.base.Preconditions;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import static com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys.*;

public final class MinecraftRenderState {

    private static final PipelineBinding OPAQUE = preset(false, true, true);
    private static final PipelineBinding TRANSPARENT = preset(true, true, false);
    private static final PipelineBinding OVERLAY = preset(true, false, true);
    private static final KnowledgeCheckpoint CLEAR = new KnowledgeCheckpoint()
            .know(COLOR_MASK_R, true).know(COLOR_MASK_G, true).know(COLOR_MASK_B, true).know(COLOR_MASK_A, true)
            .know(DEPTH_MASK, true).know(SCISSOR, false).know(STENCIL, false).know(STENCIL_MASK, 0xff);

    private MinecraftRenderState() {
    }

    private static PipelineBinding preset(boolean blend, boolean depth, boolean write) {
        return PipelineBinding.fixedFunction(
                new BlendState(
                        blend,
                        true,
                        GL11.GL_SRC_ALPHA,
                        GL11.GL_ONE_MINUS_SRC_ALPHA,
                        GL11.GL_ONE,
                        GL11.GL_ZERO,
                        GL14.GL_FUNC_ADD,
                        GL14.GL_FUNC_ADD,
                        0b1111),
                new DepthState(
                        depth,
                        write,
                        GL11.GL_LEQUAL),
                new RasterState(
                        depth,
                        GL11.GL_BACK,
                        GL11.GL_CCW,
                        false,
                        0f,
                        0f,
                        GL11.GL_FILL));
    }

    public static void clear(@NonNull KnowledgeRuntime knowledge) {
        Preconditions.checkNotNull(knowledge);

        knowledge.commit(CLEAR);

        GL11.glColorMask(true, true, true, true);
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        GL11.glDisable(GL11.GL_STENCIL_TEST);
        GL11.glStencilMask(0xff);
        GL11.glClearStencil(0);
        GL11.glClearDepth(1d);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_STENCIL_BUFFER_BIT);
    }

    public static void restore(@NonNull KnowledgeRuntime knowledge, @NonNull FramePhase phase) {
        Preconditions.checkNotNull(knowledge);
        Preconditions.checkNotNull(phase);

        switch (phase) {
            case RENDER_OPAQUE -> OPAQUE.apply(knowledge);
            case RENDER_TRANSPARENT -> TRANSPARENT.apply(knowledge);
            case POST_UPDATE -> {
                OVERLAY.apply(knowledge);
                var resolution = new ScaledResolution(Minecraft.getMinecraft());
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glLoadIdentity();
                GL11.glOrtho(0, resolution.getScaledWidth_double(), resolution.getScaledHeight_double(), 0, -1, 1);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glLoadIdentity();
            }
            case RENDER_OVERLAY -> {
                OVERLAY.apply(knowledge);
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
            }
        }
    }
}
