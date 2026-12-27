package com.cleanroommc.kirino.gl;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL32C;

public final class GLFence {

    interface Driver {

        long insert();

        int waitFor(long fence, long timeout);

        void delete(long fence);

        void finish();
    }

    private static final Driver GL = new Driver() {

        @Override
        public long insert() {
            return GL32C.glFenceSync(GL32C.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
        }

        @Override
        public int waitFor(long handle, long timeout) {
            return GL32C.glClientWaitSync(handle, GL32C.GL_SYNC_FLUSH_COMMANDS_BIT, timeout);
        }

        @Override
        public void delete(long handle) {
            GL32C.glDeleteSync(handle);
        }

        @Override
        public void finish() {
            GL11.glFinish();
        }
    };

    private final Driver driver;
    private long fence;
    private boolean pending;
    private Thread owner;

    public GLFence() {
        this(GL);
    }

    GLFence(@NonNull Driver driver) {
        Preconditions.checkNotNull(driver);

        this.driver = driver;
    }

    private void requireThread() {
        if (owner == null) {
            owner = Thread.currentThread();
        }

        Preconditions.checkState(Thread.currentThread() == owner,
            "GPU fences must run on their owning GL thread.");
    }

    private static boolean signaled(int status) {
        return status == GL32C.GL_ALREADY_SIGNALED || status == GL32C.GL_CONDITION_SATISFIED;
    }

    public void begin() {
        requireThread();
        Preconditions.checkState(!pending, "A GPU fence is already pending.");

        pending = true;
        fence = driver.insert();
        Preconditions.checkState(fence != 0, "Failed to create the GPU fence.");
    }

    public boolean pending() {
        requireThread();
        return pending;
    }

    public boolean ready() {
        requireThread();
        if (!pending) {
            return true;
        }

        Preconditions.checkState(fence != 0, "The GPU fence is unavailable.");

        int status = driver.waitFor(fence, 0);
        if (status == GL32C.GL_TIMEOUT_EXPIRED) {
            return false;
        }

        Preconditions.checkState(signaled(status), "Failed to wait for the GPU fence.");

        release();
        return true;
    }

    public void await() {
        requireThread();
        if (pending) {
            if (fence == 0 || !signaled(driver.waitFor(fence, GL32C.GL_TIMEOUT_IGNORED))) {
                driver.finish();
            }
            release();
        }
    }

    /**
     * Releases the sync object without waiting.
     */
    public void discard() {
        requireThread();
        release();
    }

    private void release() {
        if (fence != 0) {
            driver.delete(fence);
            fence = 0;
        }
        pending = false;
    }
}
