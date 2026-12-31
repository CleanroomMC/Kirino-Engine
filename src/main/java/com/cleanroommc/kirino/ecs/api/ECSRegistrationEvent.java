package com.cleanroommc.kirino.ecs.api;

import com.google.common.base.Preconditions;
import net.minecraftforge.fml.common.eventhandler.Event;
import org.jspecify.annotations.NonNull;

import java.util.*;

public abstract class ECSRegistrationEvent<T> extends Event {

    private final Set<ECSSessionKey> sessions;
    private final Map<ECSSessionKey, List<T>> entries = new HashMap<>();

    protected ECSRegistrationEvent() {
        this(Set.of(ECSSessionKey.DEFAULT));
    }

    protected ECSRegistrationEvent(@NonNull Set<ECSSessionKey> sessions) {
        Preconditions.checkNotNull(sessions);

        this.sessions = Set.copyOf(sessions);
    }

    @NonNull
    public final Set<ECSSessionKey> sessions() {
        return sessions;
    }

    protected final void add(@NonNull ECSSessionKey session, @NonNull T value) {
        Preconditions.checkArgument(sessions.contains(Preconditions.checkNotNull(session)),
                "Unknown ECS session \"%s\".", session.name());

        entries.computeIfAbsent(session, ignored -> new ArrayList<>()).add(Preconditions.checkNotNull(value));
    }

    @NonNull
    public final List<T> registrations(@NonNull ECSSessionKey session) {
        return List.copyOf(entries.getOrDefault(Preconditions.checkNotNull(session), List.of()));
    }
}
