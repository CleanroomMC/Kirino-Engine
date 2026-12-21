package com.cleanroommc.kirino.engine.render.core.debug.hud.event;

import com.cleanroommc.kirino.engine.render.core.debug.hud.ImmediateHUD;
import com.google.common.base.Preconditions;
import com.cleanroommc.cleanroom.event.Event;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;

public class DebugHUDRegistrationEvent implements Event {

    private final List<ImmediateHUD> debugHuds = new ArrayList<>();

    public void register(@NonNull ImmediateHUD hud) {
        Preconditions.checkNotNull(hud);

        debugHuds.add(hud);
    }
}
