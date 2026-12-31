package com.cleanroommc.kirino.engine.world.context;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.engine.FramePhase;
import com.cleanroommc.kirino.engine.FramePhaseTiming;
import com.cleanroommc.kirino.engine.render.core.RenderExtensions;
import com.cleanroommc.kirino.engine.render.core.RenderStructure;
import com.cleanroommc.kirino.engine.world.type.WorldKind;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;

import java.util.function.Consumer;

public interface WorldContext<W extends WorldKind> {

    @NonNull
    default CleanECSRuntime ecs() {
        return ecs(ECSSessionKey.DEFAULT);
    }

    @NonNull CleanECSRuntime ecs(@NonNull ECSSessionKey key);
    @NonNull RenderStructure rs();
    @NonNull RenderExtensions ext();
    @NonNull Logger logger();
    @NonNull EventBus bus();

    /**
     * <p>Note: <b>must never be called manually by clients!</b></p>
     */
    void run(@NonNull FramePhase phase, boolean firstPrepare);

    /**
     * Call it to register callbacks to frame phases.
     */
    void on(@NonNull FramePhase phase, @NonNull FramePhaseTiming timing, @NonNull Consumer<WorldContext<W>> consumer);
}
