package com.cleanroommc.kirino.ecs.api.component.scan.event;

import com.cleanroommc.kirino.ecs.api.ECSRegistrationEvent;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import org.jspecify.annotations.NonNull;

import java.util.Set;

/**
 * Collects packages to search for ECS struct declarations during runtime creation.
 */
public final class StructScanningEvent extends ECSRegistrationEvent<String> {

    public StructScanningEvent() {
    }

    public StructScanningEvent(@NonNull Set<ECSSessionKey> sessions) {
        super(sessions);
    }

    public void register(@NonNull String packageName) {
        register(ECSSessionKey.DEFAULT, packageName);
    }

    public void register(@NonNull ECSSessionKey session, @NonNull String packageName) {
        add(session, packageName);
    }
}
