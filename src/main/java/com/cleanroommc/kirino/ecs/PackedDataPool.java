package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import org.jspecify.annotations.Nullable;

/**
 * Owns one packed group for a single component, with views that use the archetype's
 * row indices and remain bound when the backing storage changes.
 */
interface PackedDataPool extends RowStorage {

    void bindColumns(@Nullable PrimitiveArray[] columns);
}
