package com.cleanroommc.kirino.ecs.api;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * The default session must exist. Each key must keep the same services for the lifetime of the world.
 */
@FunctionalInterface
public interface ECSSessionProvider {

    @Nullable
    ECSSession session(@NonNull ECSSessionKey key);
}
