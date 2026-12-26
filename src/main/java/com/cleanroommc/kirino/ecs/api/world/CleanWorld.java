package com.cleanroommc.kirino.ecs.api.world;

import com.cleanroommc.anone.canon.MustNotCallAt;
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

import static com.cleanroommc.anone.canon.CallPosition.ANYWHERE;

/**
 * Base class for a world that coordinates ECS updates and structural commits.
 */
public abstract class CleanWorld {

    /**
     * Entity manager used by the world and its flows.
     */
    protected final @NonNull EntityManager entityManager;

    /**
     * Scheduler used by the world and its flows.
     */
    protected final @NonNull JobScheduler jobScheduler;

    /**
     * Binds the services used for world updates.
     *
     * @param entityManager Entity manager for this world
     * @param jobScheduler Scheduler for the same ECS session
     * @throws NullPointerException If either service is null
     */
    public CleanWorld(@NonNull EntityManager entityManager, @NonNull JobScheduler jobScheduler) {
        this.entityManager = Preconditions.checkNotNull(entityManager);
        this.jobScheduler = Preconditions.checkNotNull(jobScheduler);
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

    /**
     * Creates a single-system builder bound to this world's ECS services.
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

    /**
     * Advances the world's application-defined update.
     */
    public abstract void update();
}
