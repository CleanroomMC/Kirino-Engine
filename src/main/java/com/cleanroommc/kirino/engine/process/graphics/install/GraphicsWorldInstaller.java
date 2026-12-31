package com.cleanroommc.kirino.engine.process.graphics.install;

import com.cleanroommc.kirino.engine.FramePhase;
import com.cleanroommc.kirino.engine.FramePhaseTiming;
import com.cleanroommc.kirino.engine.ShutdownManager;
import com.cleanroommc.kirino.engine.render.core.RenderStructure;
import com.cleanroommc.kirino.engine.resource.ResourceLayout;
import com.cleanroommc.kirino.engine.world.ModuleInstaller;
import com.cleanroommc.kirino.engine.world.context.GraphicsWorldView;
import com.cleanroommc.kirino.engine.world.context.WorldContext;
import com.cleanroommc.kirino.engine.world.type.Graphics;
import com.cleanroommc.kirino.gl.debug.*;
import com.google.common.base.Preconditions;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;

import java.util.List;

public class GraphicsWorldInstaller implements ModuleInstaller<Graphics> {

    private boolean init = false;

    private void prepare(WorldContext<Graphics> context) {
        if (init) {
            return;
        }

        GraphicsWorldView view = castGraphics(context);
        RenderStructure rs = view.rs();
        boolean validSchedule = !rs.enablePostProcessing || rs.postProcessingSchedule.getSubpassCount() >= 1;
        Preconditions.checkState(validSchedule, "PostProcessingSchedule subpass count must be greater than 0 when post-processing is enabled.");

        // must be enabled at the first
        if (rs.enableKhrDebug) {
            final Logger debugLogger = LogManager.getLogger("Kirino KHRDebug");
            debugLogger.info("Kirino KHRDebug service started.");
            KHRDebug.enable(debugLogger, List.of(
                    new DebugMessageFilter(DebugMsgSource.ANY, DebugMsgType.ERROR, DebugMsgSeverity.ANY),
                    new DebugMessageFilter(DebugMsgSource.ANY, DebugMsgType.MARKER, DebugMsgSeverity.ANY)));
            ShutdownManager.register(() -> {
                KHRDebug.disable();
                debugLogger.info("Kirino KHRDebug service ended. Debug message callback released.");
            });
        }

        GraphicsRuntimeBundleInit.init(view);
        BuiltinShaderBundleInit.init(view);
        RuntimeShaderBundleInit.init(view);
        McIntegrationBundleInit.init(view);
        RenderExtensionsInit.init(view);
        FrameBindingsInit.init(view);
        McSceneViewStateInit.init(view);

        init = true;
    }

    @Override
    public void install(@NonNull WorldContext<Graphics> context, @NonNull ResourceLayout layout) {
        context.on(FramePhase.PREPARE, FramePhaseTiming.BEFORE, this::prepare);
    }
}
