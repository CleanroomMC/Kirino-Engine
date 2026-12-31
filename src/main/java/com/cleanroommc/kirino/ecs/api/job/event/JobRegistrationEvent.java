package com.cleanroommc.kirino.ecs.api.job.event;

import com.cleanroommc.kirino.ecs.api.ECSRegistrationEvent;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import org.jspecify.annotations.NonNull;

import java.util.Set;

/**
 * Collects parallel job classes during runtime bootstrap after component schemas are prepared.
 */
public class JobRegistrationEvent extends ECSRegistrationEvent<Class<? extends ParallelJob>> {

    public JobRegistrationEvent() {
    }

    public JobRegistrationEvent(@NonNull Set<ECSSessionKey> sessions) {
        super(sessions);
    }

    public void register(@NonNull Class<? extends ParallelJob> parallelJobClass) {
        register(ECSSessionKey.DEFAULT, parallelJobClass);
    }

    public void register(@NonNull ECSSessionKey session, @NonNull Class<? extends ParallelJob> parallelJobClass) {
        add(session, parallelJobClass);
    }
}
