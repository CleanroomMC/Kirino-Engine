package com.cleanroommc.kirino.gl;

import org.junit.jupiter.api.Test;
import org.lwjgl.opengl.GL32C;

import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class GLFenceTest {

    private static final class Driver implements GLFence.Driver {

        long handle = 7;
        int status = GL32C.GL_TIMEOUT_EXPIRED;
        long timeout;
        int waits;
        int deleted;
        int finishes;

        @Override
        public long insert() {
            return handle;
        }

        @Override
        public int waitFor(long value, long timeout) {
            assertEquals(handle, value);
            this.timeout = timeout;
            waits++;
            return status;
        }

        @Override
        public void delete(long value) {
            assertEquals(handle, value);
            deleted++;
        }

        @Override
        public void finish() {
            finishes++;
        }
    }

    private final Driver driver = new Driver();
    private final GLFence fence = new GLFence(driver);

    @Test
    void testPoll() {
        fence.begin();
        assertThrows(IllegalStateException.class, fence::begin);
        assertFalse(fence.ready());
        assertEquals(0, driver.timeout);
        assertEquals(0, driver.deleted);

        driver.status = GL32C.GL_ALREADY_SIGNALED;
        assertTrue(fence.ready());
        assertTrue(fence.ready());
        assertFalse(fence.pending());
        assertEquals(1, driver.deleted);
        assertEquals(0, driver.finishes);
    }

    @Test
    void testAwaitAndDiscard() {
        fence.begin();
        driver.status = GL32C.GL_CONDITION_SATISFIED;
        fence.await();
        assertFalse(fence.pending());
        assertEquals(GL32C.GL_TIMEOUT_IGNORED, driver.timeout);
        assertEquals(1, driver.deleted);

        fence.begin();
        fence.discard();
        fence.discard();
        assertFalse(fence.pending());
        assertEquals(1, driver.waits);
        assertEquals(0, driver.finishes);
        assertEquals(2, driver.deleted);
    }

    @Test
    void testFinishFallback() {
        fence.begin();
        driver.status = GL32C.GL_WAIT_FAILED;
        assertThrows(IllegalStateException.class, fence::ready);
        assertTrue(fence.pending());
        fence.await();
        assertFalse(fence.pending());
        assertEquals(1, driver.finishes);
        assertEquals(1, driver.deleted);

        driver.handle = 0;
        assertThrows(IllegalStateException.class, fence::begin);
        fence.await();
        assertFalse(fence.pending());
        assertEquals(2, driver.finishes);
        assertEquals(1, driver.deleted);
    }

    @Test
    void testThreadOwnership() {
        fence.begin();
        CompletableFuture.runAsync(() -> {
            assertThrows(IllegalStateException.class, fence::pending);
            assertThrows(IllegalStateException.class, fence::ready);
            assertThrows(IllegalStateException.class, fence::await);
            assertThrows(IllegalStateException.class, fence::discard);
        }).join();
        assertTrue(fence.pending());
        fence.discard();
        assertEquals(1, driver.deleted);
    }
}
