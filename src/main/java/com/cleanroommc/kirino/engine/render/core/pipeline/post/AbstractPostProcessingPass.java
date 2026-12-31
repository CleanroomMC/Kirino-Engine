package com.cleanroommc.kirino.engine.render.core.pipeline.post;

import com.cleanroommc.kirino.engine.render.core.pipeline.Renderer;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.DrawQueue;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.DrawQueuePolicy;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.cmd.LowLevelDC;
import com.cleanroommc.kirino.engine.render.core.pipeline.pass.Subpass;
import com.cleanroommc.kirino.engine.render.core.pipeline.state.PipelineStateObject;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.binding.BindingPlan;
import com.cleanroommc.kirino.gl.framebuffer.ColorAttachment2D;
import com.cleanroommc.kirino.gl.framebuffer.Framebuffer;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.cleanroommc.kirino.gl.vao.VAO;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;

public abstract class AbstractPostProcessingPass extends Subpass {

    private static final BindingPlan.Key SCREEN = new BindingPlan.Key(BindingPlan.Target.TEXTURE, "screenTexture");

    private final ResourceSlot<VAO> fullscreenTriangleVao;

    /**
     * @param renderer A global renderer
     * @param pso A pipeline state object (pipeline parameters)
     * @param fullscreenTriangleVao The global fullscreen triangle VAO
     */
    public AbstractPostProcessingPass(
            @NonNull ResourceSlot<Renderer> renderer,
            @NonNull PipelineStateObject pso,
            @NonNull ResourceSlot<VAO> fullscreenTriangleVao) {

        super(renderer, pso);
        Preconditions.checkNotNull(fullscreenTriangleVao);

        this.fullscreenTriangleVao = fullscreenTriangleVao;
    }

    @Nullable
    @Override
    public DrawQueuePolicy hintDrawQueuePolicy() {
        return null;
    }

    @Override
    protected boolean hintSimplifyDrawQueue() {
        return false;
    }

    @Override
    @NonNull
    protected ClaimedScopeHandle bindResources(
            @NonNull ResourceStorage storage,
            @NonNull ShaderProgram program,
            @Nullable Object payload) {

        Preconditions.checkNotNull(payload);

        Framebuffer framebuffer = (Framebuffer) payload;
        ColorAttachment2D colorAttachment = (ColorAttachment2D) framebuffer.getColorAttachment(0);
        var bindings = storage.get(renderer).bindings();
        bindings.resources.set(bindings.plan.slot(SCREEN), colorAttachment.texture2D.textureID());
        return bindings.bind(program);
    }

    @Override
    protected void execute(
            @NonNull ResourceStorage storage,
            @NonNull KnowledgeRuntime glKnowledge,
            @NonNull DrawQueue drawQueue,
            @Nullable Object payload) {

        Renderer renderer_ = storage.get(renderer);
        LowLevelDC command;
        while ((command = drawQueue.dequeue()) != null) {
            renderer_.draw(command, glKnowledge);
        }
    }

    @Override
    public void collectCommands(@NonNull ResourceStorage storage, @NonNull DrawQueue drawQueue) {
        drawQueue.enqueue(LowLevelDC.acquire().fillElement(
                storage.get(fullscreenTriangleVao).vaoID,
                GL11.GL_TRIANGLES,
                3,
                GL11.GL_UNSIGNED_BYTE,
                0));
    }
}
