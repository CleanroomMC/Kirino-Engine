package com.cleanroommc.kirino.ecs.api.component.scan.event;

import com.cleanroommc.kirino.ecs.api.ECSRegistrationEvent;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import org.jspecify.annotations.NonNull;

import java.util.Set;

/**
 * Collects packages to search for ECS component declarations during runtime creation.
 */
public final class ComponentScanningEvent extends ECSRegistrationEvent<String> {

    public ComponentScanningEvent() {
    }

    public ComponentScanningEvent(@NonNull Set<ECSSessionKey> sessions) {
        super(sessions);
    }

    public void register(@NonNull String packageName) {
        register(ECSSessionKey.DEFAULT, packageName);
    }

    public void register(@NonNull ECSSessionKey session, @NonNull String packageName) {
        add(session, packageName);
    }
}
