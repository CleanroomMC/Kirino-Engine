package com.cleanroommc.kirino.engine.resource;

import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResourceStorageTest {

    @Test
    void getPresentResourceReturnsStoredInstance() throws Throwable {
        var storage = newStorage();
        var slot = new ResourceSlot<>(5, Object.class, "meshlet registry");
        var resource = new Object();
        storage.put(slot, resource);

        assertSame(resource, storage.get(slot));
    }

    @Test
    void getMissingResourceIncludesSlotDetailsInException() throws Throwable {
        var storage = newStorage();
        var slot = new ResourceSlot<>(5, Object.class, "meshlet registry");

        var failure = assertThrows(NullPointerException.class, () -> storage.get(slot));

        assertEquals("Can't resolve the resource \"" + slot + "\".", failure.getMessage());
    }

    @Test
    void sealOperationsMissingResourceRejectWithSlotDetails() throws Throwable {
        var storage = newStorage();
        var slot = new ResourceSlot<>(5, Object.class, "meshlet registry");
        String message = "Resource \"" + slot + "\" isn't in the storage yet.";

        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.isResourceSealed(slot)).getMessage());
        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.sealResource(slot)).getMessage());
    }

    @Test
    void mutationsSealedResourceRejectWithSlotDetailsAndKeepResource() throws Throwable {
        var storage = newStorage();
        var slot = new ResourceSlot<>(5, Object.class, "meshlet registry");
        var resource = new Object();
        storage.put(slot, resource);
        assertFalse(storage.isResourceSealed(slot));
        storage.sealResource(slot);
        assertTrue(storage.isResourceSealed(slot));
        String message = "The resource \"" + slot + "\" is sealed. You are no longer allowed to make changes.";

        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.put(slot, new Object())).getMessage());
        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.remove(slot)).getMessage());
        assertSame(resource, storage.get(slot));
    }

    @Test
    void mutationsSealedStorageReportsStorageBeforeCheckingSlot() throws Throwable {
        var storage = newStorage();
        var seal = Preconditions.checkNotNull(ReflectionUtils.getMethod(ResourceStorage.class, "seal", void.class));
        seal.invokeExact(storage);

        String message = "The storage is sealed. You are no longer allowed to make changes.";

        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.put(null, new Object())).getMessage());
        assertEquals(message, assertThrows(IllegalStateException.class, () -> storage.remove(null)).getMessage());
    }

    private static ResourceStorage newStorage() throws Throwable {
        var constructor = Preconditions.checkNotNull(ReflectionUtils.getConstructor(ResourceStorage.class));
        return (ResourceStorage) constructor.invokeExact();
    }
}
