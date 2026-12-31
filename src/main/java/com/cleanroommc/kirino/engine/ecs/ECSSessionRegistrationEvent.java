package com.cleanroommc.kirino.engine.ecs;

import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.google.common.base.Preconditions;
import net.minecraftforge.fml.common.eventhandler.Event;
import org.jspecify.annotations.NonNull;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ECSSessionRegistrationEvent extends Event {

    public enum Lifetime {
        ENGINE,
        WORLD
    }

    private final Map<ECSSessionKey, Lifetime> sessions = new LinkedHashMap<>();

    public ECSSessionRegistrationEvent() {
        sessions.put(ECSSessionKey.DEFAULT, Lifetime.ENGINE);
    }

    public void register(@NonNull ECSSessionKey key, @NonNull Lifetime lifetime) {
        Preconditions.checkNotNull(key);
        Preconditions.checkNotNull(lifetime);
        Preconditions.checkArgument(sessions.putIfAbsent(key, lifetime) == null,
                "Duplicate ECS session \"%s\".", key.name());
    }

    Map<ECSSessionKey, Lifetime> registrations() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(sessions));
    }
}
