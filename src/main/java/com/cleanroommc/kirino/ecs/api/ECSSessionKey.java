package com.cleanroommc.kirino.ecs.api;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

public record ECSSessionKey(@NonNull String name) {

    public static final ECSSessionKey DEFAULT = new ECSSessionKey("kirino:default");

    public ECSSessionKey {
        Preconditions.checkArgument(!Preconditions.checkNotNull(name).isBlank(),
            "Session name must not be blank.");
    }
}
