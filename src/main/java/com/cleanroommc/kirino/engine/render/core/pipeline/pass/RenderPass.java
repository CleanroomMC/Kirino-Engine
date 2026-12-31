package com.cleanroommc.kirino.engine.render.core.pipeline.pass;

import com.cleanroommc.kirino.engine.render.core.camera.Camera;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.DrawQueue;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.IndirectDrawBufferGenerator;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.debug.KHRDebug;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class RenderPass {

    private final Map<String, Subpass> subpassMap = new HashMap<>();
    private final Map<String, List<SubpassDecorator>> subpassDecoratorMap = new HashMap<>();
    private final List<String> subpassOrder = new ArrayList<>();
    private final DrawQueue drawQueue = new DrawQueue();

    public final String passName;
    private final ResourceSlot<IndirectDrawBufferGenerator> idbGenerator;

    private boolean sealed = false;

    /**
     * You are no longer allowed to modify subpasses and decorators after the <code>seal</code> call.
     */
    public void seal() {
        sealed = true;
    }

    public int size() {
        return subpassMap.size();
    }

    @NonNull
    public List<@NonNull ShaderProgram> programs(@NonNull ResourceStorage storage) {
        Preconditions.checkNotNull(storage);
        Preconditions.checkState(sealed, "Seal the render pass before planning bindings.");

        return subpassOrder.stream().map(name -> subpassMap.get(name).program(storage)).toList();
    }

    public RenderPass(
            @NonNull String passName,
            @NonNull ResourceSlot<IndirectDrawBufferGenerator> idbGenerator) {

        Preconditions.checkNotNull(passName);
        Preconditions.checkNotNull(idbGenerator);

        this.passName = passName;
        this.idbGenerator = idbGenerator;
    }

    public boolean hasSubpass(@NonNull String subpassName) {
        Preconditions.checkNotNull(subpassName);

        return subpassMap.containsKey(subpassName);
    }

    //<editor-fold desc="modify">
    /**
     * It silently fails when receiving a duplicate <code>subpassName</code>.
     */
    public void addSubpass(@NonNull String subpassName, @NonNull Subpass subpass) {
        Preconditions.checkNotNull(subpassName);
        Preconditions.checkNotNull(subpass);
        Preconditions.checkState(!sealed, "Must not modify subpasses when a RenderPass is sealed.");

        if (subpassMap.containsKey(subpassName)) {
            return;
        }

        subpassMap.put(subpassName, subpass);
        subpassOrder.add(subpassName);
    }

    @Nullable
    public Subpass removeSubpass(@NonNull String subpassName) {
        Preconditions.checkNotNull(subpassName);
        Preconditions.checkState(!sealed, "Must not modify subpasses when a RenderPass is sealed.");

        Subpass subpass = subpassMap.remove(subpassName);
        subpassOrder.remove(subpassName);

        return subpass;
    }

    public void clearSubpasses() {
        Preconditions.checkState(!sealed, "Must not modify subpasses when a RenderPass is sealed.");

        subpassMap.clear();
        subpassOrder.clear();
    }

    public void attachSubpassDecorator(@NonNull String subpassName, @NonNull SubpassDecorator decorator) {
        Preconditions.checkNotNull(subpassName);
        Preconditions.checkNotNull(decorator);
        Preconditions.checkState(!sealed, "Must not modify decorators when a RenderPass is sealed.");

        List<SubpassDecorator> list = subpassDecoratorMap.computeIfAbsent(subpassName, k -> new ArrayList<>());
        list.add(decorator);
    }
    //</editor-fold>

    /**
     * @param camera The optional camera instance
     */
    public void render(
            @NonNull ResourceStorage storage,
            @NonNull KnowledgeRuntime glKnowledge,
            @Nullable Camera camera) {

        render(storage, glKnowledge, camera, null, null, null);
    }

    /**
     * @param camera The optional camera instance
     * @param subpassCallback The optional callback. It'll be executed right after each subpass
     * @param subpassScopeProvider The optional scope provider
     * @param payloads The optional payload for each subpass. The length must match the number of subpasses
     */
    public void render(
            @NonNull ResourceStorage storage,
            @NonNull KnowledgeRuntime glKnowledge,
            @Nullable Camera camera,
            @Nullable SubpassCallback subpassCallback,
            @Nullable SubpassScopeProvider subpassScopeProvider,
            @Nullable Object @Nullable [] payloads) {

        Preconditions.checkNotNull(storage);
        Preconditions.checkNotNull(glKnowledge);

        if (payloads != null) {
            int count = size();
            Preconditions.checkArgument(payloads.length == count, "Payloads length (%s) must equal to the size (%s) of this render pass.", payloads.length, count);
        }

        boolean debug = KHRDebug.isEnable();
        int index = 0;
        for (String subpassName : subpassOrder) {
            if (debug) {
                KHRDebug.pushGroup(passName + " - " + subpassName);
            }
            try {
                drawQueue.clear();
                Subpass subpass = subpassMap.get(subpassName);
                subpass.collectCommands(storage, drawQueue);
                List<SubpassDecorator> list = subpassDecoratorMap.get(subpassName);
                if (list != null) {
                    for (SubpassDecorator decorator : list) {
                        subpass.decorateCommands(storage, drawQueue, decorator);
                    }
                }

                Object payload = payloads == null ? null : payloads[index];

                try (ClaimedScopeHandle ignored = subpassScopeProvider != null ?
                        subpassScopeProvider.provide(
                                index,
                                size(),
                                subpassName,
                                storage,
                                glKnowledge,
                                camera,
                                payload) : null) {

                    subpass.render(
                            storage,
                            glKnowledge,
                            drawQueue,
                            camera,
                            storage.get(idbGenerator),
                            payload);
                }

                if (subpassCallback != null) {
                    subpassCallback.run(
                            index,
                            size(),
                            subpassName,
                            storage,
                            glKnowledge,
                            camera,
                            payload);
                }
            } finally {
                if (debug) {
                    KHRDebug.popGroup();
                }
            }

            index++;
        }
    }
}
