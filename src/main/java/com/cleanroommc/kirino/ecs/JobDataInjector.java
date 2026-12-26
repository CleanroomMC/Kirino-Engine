package com.cleanroommc.kirino.ecs;

import org.jspecify.annotations.Nullable;

interface JobDataInjector {

    void inject(Object owner, @Nullable Object value);
}
