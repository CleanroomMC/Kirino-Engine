package com.cleanroommc.kirino.engine.resource;

import com.cleanroommc.anone.reveal.ReflectiveInvocation;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.ints.Int2BooleanMap;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import org.jspecify.annotations.NonNull;

public final class ResourceStorage {

    private final Int2ObjectMap<Object> storage = new Int2ObjectOpenHashMap<>();
    private final Int2BooleanMap resourceSealed = new Int2BooleanOpenHashMap();

    @ReflectiveInvocation
    private ResourceStorage() {
    }

    private boolean sealed = false;

    public boolean isStorageSealed() {
        return sealed;
    }

    @ReflectiveInvocation
    private void seal() {
        sealed = true;
    }

    public <T> boolean isResourceSealed(@NonNull ResourceSlot<T> slot) {
        Preconditions.checkNotNull(slot);
        Preconditions.checkState(has(slot), "Resource \"%s\" isn't in the storage yet.", slot);

        return isResourceSealedInternal(slot);
    }

    private boolean isResourceSealedInternal(@NonNull ResourceSlot<?> slot) {
        if (sealed) {
            return true;
        }

        return resourceSealed.get(slot.id());
    }

    public <T> void sealResource(@NonNull ResourceSlot<T> slot) {
        Preconditions.checkNotNull(slot);
        Preconditions.checkState(has(slot), "Resource \"%s\" isn't in the storage yet.", slot);

        resourceSealed.put(slot.id(), true);
    }

    public <T> boolean has(@NonNull ResourceSlot<T> slot) {
        Preconditions.checkNotNull(slot);

        return storage.containsKey(slot.id());
    }

    @NonNull
    @SuppressWarnings("unchecked")
    public <T> T get(@NonNull ResourceSlot<T> slot) {
        Preconditions.checkNotNull(slot);

        T result = (T) storage.get(slot.id());
        return Preconditions.checkNotNull(result, "Can't resolve the resource \"%s\".", slot);
    }

    public <T> void put(@NonNull ResourceSlot<T> slot, @NonNull T resource) {
        Preconditions.checkState(!sealed, "The storage is sealed. You are no longer allowed to make changes.");
        Preconditions.checkNotNull(slot);
        Preconditions.checkNotNull(resource);
        Preconditions.checkState(!isResourceSealedInternal(slot),
                "The resource \"%s\" is sealed. You are no longer allowed to make changes.", slot);

        storage.put(slot.id(), resource);
    }

    public void remove(@NonNull ResourceSlot<?> slot) {
        Preconditions.checkState(!sealed, "The storage is sealed. You are no longer allowed to make changes.");
        Preconditions.checkNotNull(slot);
        Preconditions.checkState(!isResourceSealedInternal(slot),
                "The resource \"%s\" is sealed. You are no longer allowed to make changes.", slot);

        storage.remove(slot.id());
    }
}
