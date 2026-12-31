package com.cleanroommc.kirino.engine.ecs;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.ecs.api.ECSSessionProvider;
import com.google.common.base.Preconditions;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

public final class EngineECS implements ECSSessionProvider, AutoCloseable {

    private final Logger logger;
    private final Map<ECSSessionKey, CleanECSRuntime> sessions;
    private final List<CleanECSRuntime> world;

    public EngineECS(@NonNull EventBus events, @NonNull Logger logger) {
        this.logger = Preconditions.checkNotNull(logger);
        var event = new ECSSessionRegistrationEvent();
        Preconditions.checkNotNull(events).post(event);

        var registrations = event.registrations();
        sessions = CleanECSRuntime.createSessions(events, logger, registrations.keySet());
        world = registrations.entrySet().stream()
                .filter(entry -> entry.getValue() == ECSSessionRegistrationEvent.Lifetime.WORLD)
                .map(entry -> sessions.get(entry.getKey()))
                .toList();
    }

    @NonNull
    @Override
    public CleanECSRuntime session(@NonNull ECSSessionKey key) {
        var session = sessions.get(Preconditions.checkNotNull(key));
        Preconditions.checkArgument(session != null, "Unknown ECS session \"%s\".", key.name());

        return session;
    }

    @NonNull
    public CompletableFuture<Void> quiesceWorld() {
        return quiesce(world);
    }

    private static CompletableFuture<Void> quiesce(Collection<CleanECSRuntime> runtimes) {
        return CompletableFuture.allOf(runtimes.stream()
                .map(CleanECSRuntime::quiesce)
                .toArray(CompletableFuture[]::new));
    }

    public void resetWorld() {
        finish(world, true);
    }

    public void closeWorld() {
        finish(world, false);
    }

    @Override
    public void close() {
        finish(sessions.values(), false);
    }

    private void finish(Collection<CleanECSRuntime> runtimes, boolean reset) {
        quiesce(runtimes).handle((unused, failure) -> null).join();

        IllegalStateException failure = null;

        for (var runtime : runtimes) {
            if (!reset && runtime.state() == CleanECSRuntime.State.CLOSED) {
                continue;
            }

            try {
                if (reset) {
                    runtime.reset();
                } else {
                    runtime.close();
                }
            } catch (Throwable cause) {
                var expected = reset ? CleanECSRuntime.State.RUNNING : CleanECSRuntime.State.CLOSED;
                if (runtime.state() == expected) {
                    logger.error("ECS execution failed before cleanup.", cause);
                    continue;
                }

                if (failure == null) {
                    failure = new IllegalStateException("Failed to clean up ECS sessions.", cause);
                } else {
                    failure.addSuppressed(cause);
                }
            }
        }

        if (failure != null) {
            throw failure;
        }
    }
}
