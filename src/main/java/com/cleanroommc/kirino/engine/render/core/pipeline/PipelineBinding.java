package com.cleanroommc.kirino.engine.render.core.pipeline;

import com.cleanroommc.kirino.engine.render.core.pipeline.state.BlendState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.DepthState;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.PipelineStateObject;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.RasterState;
import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeCheckpoint;
import com.cleanroommc.kirino.engine.semantic.KnowledgeKey;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.buffer.view.EBOView;
import com.cleanroommc.kirino.gl.buffer.view.IDBView;
import com.cleanroommc.kirino.gl.buffer.view.ParameterBufferView;
import com.cleanroommc.kirino.gl.buffer.view.VBOView;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys.*;

public final class PipelineBinding {

    private record Operation(Predicate<KnowledgeRuntime> known, Runnable apply) {
    }

    private static final KnowledgeCheckpoint STANDARD_CLIP = new KnowledgeCheckpoint().know(CLIP_DEPTH_MODE, GL45.GL_NEGATIVE_ONE_TO_ONE);

    final int program;
    private final int clipDepthMode;
    private final KnowledgeCheckpoint state = new KnowledgeCheckpoint();
    private final List<Operation> operations = new ArrayList<>();
    private final List<KnowledgeKey<?>> keys;

    private <T> void setting(KnowledgeKey<T> key, T value, Runnable apply) {
        state.know(key, value);
        operations.add(new Operation(k -> k.matches(key, value), apply));
    }

    PipelineBinding(PipelineStateObject pipeline, int program) {
        this(pipeline.blendState(), pipeline.depthState(), pipeline.rasterState(), program);
    }

    private PipelineBinding(BlendState blend, DepthState depth, RasterState raster, int program) {
        this.program = program;
        clipDepthMode = depth.clipDepthMode();
        blend(blend);
        depth(depth);
        raster(raster);
        setting(SHADER_PROGRAM, program, () -> ShaderProgram.useRaw(program));
        if (program == 0) {
            fixedFunctionInputs();
        }
        keys = List.of(state.keys());
        Preconditions.checkState(operations.size() <= Integer.SIZE);
    }

    @NonNull
    public static PipelineBinding fixedFunction(
            @NonNull BlendState blend,
            @NonNull DepthState depth,
            @NonNull RasterState raster) {

        Preconditions.checkNotNull(blend);
        Preconditions.checkNotNull(depth);
        Preconditions.checkNotNull(raster);

        return new PipelineBinding(blend, depth, raster, 0);
    }

    private void fixedFunctionInputs() {
        setting(VAO, 0, () -> com.cleanroommc.kirino.gl.vao.VAO.bind(0));
        setting(VBO, 0, () -> VBOView.bindRaw(0));
        state.know(EBO, 0);
        operations.add(new Operation(k -> k.matches(VAO, 0) && k.matches(EBO, 0),
                () -> EBOView.bindRaw(0)));
        setting(IDB, 0, () -> IDBView.bindRaw(0));
        setting(PARAMETER_BUFFER, 0, () -> ParameterBufferView.bindRaw(0));
    }

    ClaimedScopeHandle bind(KnowledgeRuntime knowledge) {
        boolean restoreClip = clipDepthMode == GL45.GL_ZERO_TO_ONE && !knowledge.matches(CLIP_DEPTH_MODE, clipDepthMode);
        apply(knowledge);
        var scope = knowledge.claim(keys);
        if (!restoreClip) {
            return scope;
        }

        return () -> {
            scope.release();
            knowledge.commit(STANDARD_CLIP);
            GL45.glClipControl(GL20.GL_LOWER_LEFT, GL45.GL_NEGATIVE_ONE_TO_ONE);
        };
    }

    public void apply(@NonNull KnowledgeRuntime knowledge) {
        Preconditions.checkNotNull(knowledge);

        int changes = 0;
        for (int i = 0; i < operations.size(); i++) {
            if (!operations.get(i).known.test(knowledge)) {
                changes |= 1 << i;
            }
        }
        if (changes != 0) {
            knowledge.commit(state);
            while (changes != 0) {
                int i = Integer.numberOfTrailingZeros(changes);
                operations.get(i).apply.run();
                changes &= changes - 1;
            }
        }
    }

    private void enable(KnowledgeKey<Boolean> key, int capability, boolean enabled) {
        setting(key, enabled, () -> {
            if (enabled) {
                GL11.glEnable(capability);
            } else {
                GL11.glDisable(capability);
            }
        });
    }

    private void blend(BlendState blend) {
        int mask = blend.colorWriteMask();
        boolean r = (mask & 1) != 0;
        boolean g = (mask & 2) != 0;
        boolean b = (mask & 4) != 0;
        boolean a = (mask & 8) != 0;
        state.know(COLOR_MASK_R, r).know(COLOR_MASK_G, g).know(COLOR_MASK_B, b).know(COLOR_MASK_A, a);
        operations.add(new Operation(k -> k.matches(COLOR_MASK_R, r) && k.matches(COLOR_MASK_G, g)
                && k.matches(COLOR_MASK_B, b) && k.matches(COLOR_MASK_A, a), () -> GL11.glColorMask(r, g, b, a)));

        enable(BLEND, GL11.GL_BLEND, blend.enabled());
        if (!blend.enabled() && program != 0) {
            return;
        }

        int srcAlpha = blend.separate() ? blend.srcAlpha() : blend.srcRGB();
        int dstAlpha = blend.separate() ? blend.dstAlpha() : blend.dstRGB();
        int eqAlpha = blend.separate() ? blend.eqAlpha() : blend.eqRGB();
        state.know(BLEND_FUNC_SRC_RGB, blend.srcRGB()).know(BLEND_FUNC_DST_RGB, blend.dstRGB())
                .know(BLEND_FUNC_SRC_ALPHA, srcAlpha).know(BLEND_FUNC_DST_ALPHA, dstAlpha);
        operations.add(new Operation(k -> k.matches(BLEND_FUNC_SRC_RGB, blend.srcRGB())
                && k.matches(BLEND_FUNC_DST_RGB, blend.dstRGB()) && k.matches(BLEND_FUNC_SRC_ALPHA, srcAlpha)
                && k.matches(BLEND_FUNC_DST_ALPHA, dstAlpha),
                () -> GL14.glBlendFuncSeparate(blend.srcRGB(), blend.dstRGB(), srcAlpha, dstAlpha)));
        state.know(BLEND_EQ_RGB, blend.eqRGB()).know(BLEND_EQ_ALPHA, eqAlpha);
        operations.add(new Operation(k -> k.matches(BLEND_EQ_RGB, blend.eqRGB()) && k.matches(BLEND_EQ_ALPHA, eqAlpha),
                () -> GL20.glBlendEquationSeparate(blend.eqRGB(), eqAlpha)));
    }

    private void depth(DepthState depth) {
        setting(CLIP_DEPTH_MODE, clipDepthMode, () -> GL45.glClipControl(GL20.GL_LOWER_LEFT, clipDepthMode));
        enable(DEPTH, GL11.GL_DEPTH_TEST, depth.depthTest());
        if (depth.depthTest()) {
            setting(DEPTH_FUNC, depth.depthFunc(), () -> GL11.glDepthFunc(depth.depthFunc()));
        }
        setting(DEPTH_MASK, depth.depthWrite(), () -> GL11.glDepthMask(depth.depthWrite()));
    }

    private void raster(RasterState raster) {
        enable(SCISSOR, GL11.GL_SCISSOR_TEST, false);
        enable(STENCIL, GL11.GL_STENCIL_TEST, false);
        enable(CULL, GL11.GL_CULL_FACE, raster.cullEnable());
        if (raster.cullEnable()) {
            setting(CULL_FACE, raster.cullFace(), () -> GL11.glCullFace(raster.cullFace()));
        }
        setting(FRONT_FACE, raster.frontFace(), () -> GL11.glFrontFace(raster.frontFace()));
        setting(POLYGON_MODE_FRONT_N_BACK, raster.polygonMode(),
                () -> GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, raster.polygonMode()));
        enable(POLYGON_OFFSET, GL11.GL_POLYGON_OFFSET_FILL, raster.polygonOffset());
        if (raster.polygonOffset()) {
            float factor = raster.polygonOffsetFactor();
            float units = raster.polygonOffsetUnits();
            state.know(POLYGON_OFFSET_FACTOR, factor).know(POLYGON_OFFSET_UNITS, units);
            operations.add(new Operation(k -> k.matches(POLYGON_OFFSET_FACTOR, factor) && k.matches(POLYGON_OFFSET_UNITS, units),
                    () -> GL11.glPolygonOffset(factor, units)));
        }
    }
}
