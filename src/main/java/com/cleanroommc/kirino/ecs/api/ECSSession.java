package com.cleanroommc.kirino.ecs.api;

import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import org.jspecify.annotations.NonNull;

public interface ECSSession {

    @NonNull
    EntityManager entityManager();

    @NonNull
    JobScheduler jobScheduler();
}
