package com.cleanroommc.kirino.ecs.api.world;

import com.cleanroommc.anone.canon.MustNotCallAt;
import com.cleanroommc.kirino.ecs.api.ECSSession;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.ecs.api.ECSSessionProvider;
import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateCallback;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateCallback.ValidationAware;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityDestroyCallback;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SingleFlow;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SystemExeFlowGraph.Builder;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

import java.util.Map;

import static com.cleanroommc.anone.canon.CallPosition.ANYWHERE;

/**
 * Base class for a world that coordinates ECS updates and structural commits.
 */
public abstract class CleanWorld {

    private record Services(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) implements ECSSession {
    }

    private final ECSSessionProvider sessions;

    protected final @NonNull EntityManager entityManager;
    protected final @NonNull JobScheduler jobScheduler;

    /**
     * Binds the services used for world updates.
     *
     * @param entityManager Entity manager for this world
     * @param jobScheduler Scheduler for the same ECS session
     * @throws NullPointerException If either service is null
     */
    public CleanWorld(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        this(Map.of(ECSSessionKey.DEFAULT, new Services(entityManager, jobScheduler))::get);
    }

    public CleanWorld(@NonNull ECSSessionProvider sessions) {
        this.sessions = Preconditions.checkNotNull(sessions);
        var defaults = ecs(ECSSessionKey.DEFAULT);
        entityManager = Preconditions.checkNotNull(defaults.entityManager());
        jobScheduler = Preconditions.checkNotNull(defaults.jobScheduler());
    }

    @NonNull
    protected final ECSSession ecs(@NonNull ECSSessionKey key) {
        var session = sessions.session(Preconditions.checkNotNull(key));
        Preconditions.checkArgument(session != null, "Unknown ECS session \"%s\".", key.name());

        return session;
    }

    @NonNull
    protected final EntityManager entityManager(@NonNull ECSSessionKey key) {
        return ecs(key).entityManager();
    }

    @NonNull
    protected final JobScheduler jobScheduler(@NonNull ECSSessionKey key) {
        return ecs(key).jobScheduler();
    }

    /**
     * Commits deferred commands through {@link EntityManager#flush()}.
     */
    @MustNotCallAt(
            position = ANYWHERE,
            scopeRoot = {EntityCreateCallback.class, ValidationAware.class, EntityDestroyCallback.class})
    protected final void flushECS() {
        entityManager.flush();
    }

    @MustNotCallAt(
            position = ANYWHERE,
            scopeRoot = {EntityCreateCallback.class, ValidationAware.class, EntityDestroyCallback.class})
    protected final void flushECS(@NonNull ECSSessionKey key) {
        entityManager(key).flush();
    }

    /**
     * Creates a single-system builder bound to this world's default ECS session.
     *
     * @param type Exact type of the system instance added to the builder
     * @param <T> System type
     * @return A new mutable builder
     * @throws NullPointerException If the type is null
     */
    @NonNull
    public final <T extends CleanSystem> Builder<@NonNull SingleFlow<@NonNull T>> newSingleFlowBuilder(
            @NonNull Class<@NonNull T> type) {

        return CleanSystem.newSingleFlowBuilder(entityManager, jobScheduler, type);
    }

    @NonNull
    public final <T extends CleanSystem> Builder<@NonNull SingleFlow<@NonNull T>> newSingleFlowBuilder(
            @NonNull ECSSessionKey key,
            @NonNull Class<@NonNull T> type) {

        var session = ecs(key);

        return CleanSystem.newSingleFlowBuilder(session.entityManager(), session.jobScheduler(), type);
    }

    /**
     * Advances the world's application-defined update.
     */
    public abstract void update();
}
