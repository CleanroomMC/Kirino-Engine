package com.cleanroommc.kirino.engine.process.graphics.view;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.engine.FramePhase;
import com.cleanroommc.kirino.engine.ecs.EngineECS;
import com.cleanroommc.kirino.engine.FramePhaseTiming;
import com.cleanroommc.kirino.engine.render.core.*;
import com.cleanroommc.kirino.engine.render.core.pipeline.FramebufferBinding;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.cmd.LowLevelDC;
import com.cleanroommc.kirino.engine.render.core.pipeline.post.FrameFinalizer;
import com.cleanroommc.kirino.engine.render.usage.McIntegrationBundle;
import com.cleanroommc.kirino.engine.render.usage.McSceneViewState;
import com.cleanroommc.kirino.engine.render.usage.minecraft.MinecraftRenderState;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.cleanroommc.kirino.engine.semantic.KnowledgeCheckpoint;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.engine.world.context.GraphicsWorldView;
import com.cleanroommc.kirino.engine.world.context.WorldContext;
import com.cleanroommc.kirino.engine.world.type.Graphics;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class GraphicsWorldViewImpl implements GraphicsWorldView {

    //<editor-fold desc="boilerplate">
    private final EngineECS ecs;
    private final RenderStructure render;
    private final RenderExtensions extensions;
    private final EventBus eventBus;
    private final Logger logger;
    private final ResourceStorage storage;
    private final BuiltinShaderBundle builtinShaderBundle;
    private final RuntimeShaderBundle runtimeShaderBundle;
    private final GraphicsRuntimeBundle graphicsRuntimeBundle;
    private final McIntegrationBundle mcIntegrationBundle;
    private final McSceneViewState mcSceneViewState;
    private final ShaderIntrospection shaderIntrospection;

    public GraphicsWorldViewImpl(
            @NonNull EngineECS ecs,
            @NonNull RenderStructure render,
            @NonNull RenderExtensions extensions,
            @NonNull EventBus eventBus,
            @NonNull Logger logger,
            @NonNull ResourceStorage storage,
            @NonNull BuiltinShaderBundle builtinShaderBundle,
            @NonNull RuntimeShaderBundle runtimeShaderBundle,
            @NonNull GraphicsRuntimeBundle graphicsRuntimeBundle,
            @NonNull McIntegrationBundle mcIntegrationBundle,
            @NonNull McSceneViewState mcSceneViewState,
            @NonNull ShaderIntrospection shaderIntrospection) {

        Preconditions.checkNotNull(ecs);
        Preconditions.checkNotNull(render);
        Preconditions.checkNotNull(extensions);
        Preconditions.checkNotNull(eventBus);
        Preconditions.checkNotNull(logger);
        Preconditions.checkNotNull(storage);
        Preconditions.checkNotNull(builtinShaderBundle);
        Preconditions.checkNotNull(runtimeShaderBundle);
        Preconditions.checkNotNull(graphicsRuntimeBundle);
        Preconditions.checkNotNull(mcIntegrationBundle);
        Preconditions.checkNotNull(mcSceneViewState);
        Preconditions.checkNotNull(shaderIntrospection);

        this.ecs = ecs;
        this.render = render;
        this.extensions = extensions;
        this.eventBus = eventBus;
        this.logger = logger;
        this.storage = storage;
        this.builtinShaderBundle = builtinShaderBundle;
        this.runtimeShaderBundle = runtimeShaderBundle;
        this.graphicsRuntimeBundle = graphicsRuntimeBundle;
        this.mcIntegrationBundle = mcIntegrationBundle;
        this.mcSceneViewState = mcSceneViewState;
        this.shaderIntrospection = shaderIntrospection;
    }

    @NonNull
    @Override
    public CleanECSRuntime ecs(@NonNull ECSSessionKey key) {
        return ecs.session(key);
    }

    @NonNull
    @Override
    public RenderStructure rs() {
        return render;
    }

    @NonNull
    @Override
    public RenderExtensions ext() {
        return extensions;
    }

    @NonNull
    @Override
    public Logger logger() {
        return logger;
    }

    @NonNull
    @Override
    public EventBus bus() {
        return eventBus;
    }

    @NonNull
    @Override
    public ResourceStorage storage() {
        return storage;
    }

    @NonNull
    @Override
    public ShaderIntrospection shaderi() {
        return shaderIntrospection;
    }

    @NonNull
    @Override
    public BuiltinShaderBundle shaderbb() {
        return builtinShaderBundle;
    }

    @NonNull
    @Override
    public RuntimeShaderBundle shaderrb() {
        return runtimeShaderBundle;
    }

    @NonNull
    @Override
    public GraphicsRuntimeBundle graphicsb() {
        return graphicsRuntimeBundle;
    }

    @NonNull
    @Override
    public McIntegrationBundle mcib() {
        return mcIntegrationBundle;
    }

    @NonNull
    @Override
    public McSceneViewState mcscene() {
        return mcSceneViewState;
    }

    private final Map<FramePhase,
            Map<FramePhaseTiming, List<Consumer<WorldContext<Graphics>>>>> callbacks =
            new Object2ObjectOpenHashMap<>();

    private static final KnowledgeCheckpoint EXTERNAL = new KnowledgeCheckpoint().unknownDomain("gl");

    @Override
    public void run(@NonNull FramePhase phase, boolean firstPrepare) {
        Preconditions.checkNotNull(phase);

        if (firstPrepare || phase == FramePhase.PREPARE) {
            notifyCallbacks(phase, FramePhaseTiming.BEFORE);
            notifyCallbacks(phase, FramePhaseTiming.AFTER);
            return;
        }

        var knowledge = storage.get(graphicsb().glKnowledge);
        var debug = render.enableShaderDebug ? storage.get(graphicsb().renderer).bindings().debug() : null;
        boolean retained = false;
        try {
            if (debug != null && phase == FramePhase.PRE_UPDATE) {
                debug.beginFrame();
            }
            runPhase(phase, knowledge);
            if (debug != null && phase == FramePhase.RENDER_OVERLAY) {
                debug.endFrame();
            }
            retained = phase == FramePhase.UPDATE || phase == FramePhase.POST_UPDATE;
        } catch (RuntimeException | Error failure) {
            if (debug != null) {
                debug.abortFrame();
            }
            throw failure;
        } finally {
            if (!retained) {
                knowledge.commit(EXTERNAL);
            }
        }
    }

    private void runPhase(FramePhase phase, KnowledgeRuntime knowledge) {
        var frame = storage.get(graphicsb().frameFinalizer);
        try {
            if (phase == FramePhase.PRE_UPDATE) {
                frame.updateResolution();
            } else if (phase == FramePhase.RENDER_OPAQUE) {
                var target = frame.acquireFramebufferStore().getMainFramebuffer().framebuffer;
                storage.get(graphicsb().debugHudManager).updateWorld(this);
                mcscene().prepareTerrain(storage.get(mcscene().terrainRenderer), target.width(), target.height());
            }
            bindTarget(frame, phase, knowledge);
            if (phase == FramePhase.PRE_UPDATE) {
                MinecraftRenderState.clear(knowledge);
            }
            if (runCallbacks(phase, FramePhaseTiming.BEFORE, knowledge)) {
                bindTarget(frame, phase, knowledge);
            }

            if (phase == FramePhase.POST_UPDATE) {
                frame.finalizeFramebuffer(storage, knowledge);
                mcscene().finishTerrain();
                LowLevelDC.nextGen();
            } else {
                try (var ignored = FramebufferBinding.claim(knowledge)) {
                    render(phase, knowledge);
                }
            }
            runCallbacks(phase, FramePhaseTiming.AFTER, knowledge);
        } finally {
            if (phase == FramePhase.POST_UPDATE || phase == FramePhase.RENDER_OVERLAY) {
                frame.bindMinecraftFramebuffer(knowledge);
            } else {
                frame.bindMainFramebuffer(knowledge);
            }
            MinecraftRenderState.restore(knowledge, phase);
        }
    }

    private static void bindTarget(FrameFinalizer frame, FramePhase phase, KnowledgeRuntime knowledge) {
        if (phase == FramePhase.RENDER_OVERLAY) {
            frame.bindMinecraftFramebuffer(knowledge);
        } else {
            frame.bindMainFramebuffer(knowledge);
        }
    }

    private void render(FramePhase phase, KnowledgeRuntime knowledge) {
        switch (phase) {
            case UPDATE -> mcscene().updateWorld(Minecraft.getMinecraft().world);
            case RENDER_OPAQUE -> {
                if (storage.get(mcscene().terrainRenderer).prepared()) {
                    rs().terrainResolvePassDesc.acquire().render(storage, knowledge, mcscene().camera);
                }
                storage.get(graphicsb().debugHudManager).drawWorld(this);
            }
            case RENDER_TRANSPARENT -> {
                if (storage.get(mcscene().terrainRenderer).translucent()) {
                    rs().terrainTranslucentPassDesc.acquire().render(storage, knowledge, mcscene().camera);
                }
            }
            case RENDER_OVERLAY -> storage.get(graphicsb().debugHudManager).renderOverlay();
        }
    }

    private boolean runCallbacks(FramePhase phase, FramePhaseTiming timing, KnowledgeRuntime knowledge) {
        var map = callbacks.get(phase);
        if (map == null || !map.containsKey(timing)) {
            return false;
        }

        try (var ignored = FramebufferBinding.claim(knowledge)) {
            notifyCallbacks(phase, timing);
        } finally {
            knowledge.commit(EXTERNAL);
        }
        return true;
    }

    private void notifyCallbacks(FramePhase phase, FramePhaseTiming timing) {
        var map = callbacks.get(phase);
        if (map != null) {
            var list = map.get(timing);
            if (list != null) {
                for (var callback : list) {
                    callback.accept(this);
                }
            }
        }
    }

    @Override
    public void on(@NonNull FramePhase phase, @NonNull FramePhaseTiming timing, @NonNull Consumer<WorldContext<Graphics>> consumer) {
        Preconditions.checkNotNull(phase);
        Preconditions.checkNotNull(timing);
        Preconditions.checkNotNull(consumer);

        Map<FramePhaseTiming, List<Consumer<WorldContext<Graphics>>>> map = callbacks.computeIfAbsent(phase, k -> new Object2ObjectOpenHashMap<>());
        List<Consumer<WorldContext<Graphics>>> list = map.computeIfAbsent(timing, k -> new ArrayList<>());
        list.add(consumer);
    }
    //</editor-fold>
}
