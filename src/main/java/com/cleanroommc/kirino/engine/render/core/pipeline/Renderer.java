package com.cleanroommc.kirino.engine.render.core.pipeline;

import com.cleanroommc.anone.lifecycle.MustNotClose;
import com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.cmd.LowLevelDC;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.PipelineStateObject;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeKey;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.buffer.view.IDBView;
import com.cleanroommc.kirino.gl.buffer.view.ParameterBufferView;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.cleanroommc.kirino.gl.vao.VAO;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.*;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class Renderer implements AutoCloseable {

    private static final List<KnowledgeKey<?>> INDIRECT = List.of(GLKnowledgeKeys.IDB, GLKnowledgeKeys.PARAMETER_BUFFER);

    private final ResourceStorage resourceStorage;
    private final VAO dummyVao;
    private final Runnable onDraw;
    private final Map<PipelineStateObject, PipelineBinding> pipelines = new IdentityHashMap<>();
    private FrameBindings bindings;
    private boolean closed;

    public Renderer(@NonNull ResourceStorage resourceStorage, @NonNull VAO dummyVao, @NonNull Runnable onDraw) {
        Preconditions.checkNotNull(resourceStorage);
        Preconditions.checkNotNull(dummyVao);
        Preconditions.checkNotNull(onDraw);

        this.resourceStorage = resourceStorage;
        this.dummyVao = dummyVao;
        this.onDraw = onDraw;
    }

    /**
     * A successful installation transfers ownership of the bindings to this renderer.
     */
    public void installBindings(@NonNull FrameBindings bindings) {
        Preconditions.checkState(!closed, "Renderer has been closed.");
        Preconditions.checkState(this.bindings == null, "Frame bindings are already installed.");
        Preconditions.checkNotNull(bindings);

        this.bindings = bindings;
    }

    @MustNotClose
    @NonNull
    public FrameBindings bindings() {
        Preconditions.checkState(!closed, "Renderer has been closed.");
        Preconditions.checkNotNull(bindings, "Install frame bindings after linking the programs.");

        return bindings;
    }

    @Override
    public void close() {
        closed = true;
        pipelines.clear();
        if (bindings != null) {
            bindings.close();
            bindings = null;
        }
    }

    @NonNull
    public ClaimedScopeHandle bindProgram(@NonNull ResourceSlot<ShaderProgram> slot) {
        Preconditions.checkNotNull(slot);

        return bindings().bind(resourceStorage.get(slot));
    }

    @NonNull
    public ClaimedScopeHandle bindPipeline(
            @NonNull PipelineStateObject pso,
            @NonNull KnowledgeRuntime glKnowledge) {

        Preconditions.checkState(!closed, "Renderer has been closed.");
        Preconditions.checkNotNull(pso);
        Preconditions.checkNotNull(glKnowledge);

        int program = resourceStorage.get(pso.shaderProgram()).getProgramID();
        var pipeline = pipelines.get(pso);
        if (pipeline == null || pipeline.program != program) {
            pipeline = new PipelineBinding(pso, program);
            pipelines.put(pso, pipeline);
        }

        return pipeline.bind(glKnowledge);
    }

    @NonNull
    public ClaimedScopeHandle bindDrawTarget(int framebuffer, int width, int height) {
        return FramebufferBinding.draw(bindings().knowledge(), framebuffer, width, height);
    }

    @NonNull
    public ClaimedScopeHandle bindIndirectCount(int buffer) {
        var knowledge = bindings().knowledge();
        boolean bind = !knowledge.matches(GLKnowledgeKeys.IDB, buffer);
        boolean parameter = !knowledge.matches(GLKnowledgeKeys.PARAMETER_BUFFER, buffer);
        if (bind || parameter) {
            knowledge.commit(cp -> cp.know(GLKnowledgeKeys.IDB, buffer).know(GLKnowledgeKeys.PARAMETER_BUFFER, buffer));
        }
        if (bind) {
            IDBView.bindRaw(buffer);
        }
        if (parameter) {
            ParameterBufferView.bindRaw(buffer);
        }
        return knowledge.claim(INDIRECT);
    }

    private ClaimedScopeHandle bindVao(KnowledgeRuntime knowledge, int vao) {
        if (!knowledge.matches(GLKnowledgeKeys.VAO, vao)) {
            knowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, vao).unknown(GLKnowledgeKeys.EBO));
            VAO.bind(vao);
        }
        return knowledge.claim(GLKnowledgeKeys.VAO);
    }

    public void multiDrawArraysIndirectCount(int mode, long offset, long countOffset, int maxCount, int stride) {
        var knowledge = bindings().knowledge();
        knowledge.requireKnown(GLKnowledgeKeys.IDB);
        knowledge.requireKnown(GLKnowledgeKeys.PARAMETER_BUFFER);
        try (var ignored = bindVao(knowledge, dummyVao.vaoID)) {
            GL46.glMultiDrawArraysIndirectCount(mode, offset, countOffset, maxCount, stride);
        }
        onDraw.run();
    }

    public void draw(@NonNull LowLevelDC command, @NonNull KnowledgeRuntime knowledge) {
        Preconditions.checkNotNull(command);
        Preconditions.checkNotNull(knowledge);

        try {
            Preconditions.checkState(!closed, "Renderer has been closed.");

            if (command.type == LowLevelDC.DrawType.MULTI_ELEMENTS_INDIRECT_UNIT) {
                return;
            }

            try (var ignored = bindVao(knowledge, command.vao)) {
                switch (command.type) {
                    case ELEMENTS -> GL32.glDrawElementsBaseVertex(
                            command.mode,
                            command.indicesCount,
                            command.elementType,
                            command.eboOffset,
                            command.idBaseVertex);
                    case ELEMENTS_INSTANCED -> GL31.glDrawElementsInstanced(
                            command.mode,
                            command.indicesCount,
                            command.elementType,
                            command.eboOffset,
                            command.instanceCount);
                    case MULTI_ELEMENTS_INDIRECT -> {
                        if (!knowledge.matches(GLKnowledgeKeys.IDB, command.idb)) {
                            knowledge.commit(cp -> cp.know(GLKnowledgeKeys.IDB, command.idb));
                            IDBView.bindRaw(command.idb);
                        }
                        try (var indirect = knowledge.claim(GLKnowledgeKeys.IDB)) {
                            GL43.glMultiDrawElementsIndirect(
                                    command.mode,
                                    command.elementType,
                                    command.idbOffset,
                                    command.instanceCount,
                                    command.idbStride);
                        }
                    }
                    default -> throw new IllegalArgumentException("Unsupported draw command " + command.type);
                }
                onDraw.run();
            }
        } finally {
            command.recycle();
        }
    }

    public void dummyDraw(int mode, int first, int count) {
        try (var ignored = bindVao(bindings().knowledge(), dummyVao.vaoID)) {
            GL11.glDrawArrays(mode, first, count);
        }
        onDraw.run();
    }
}
