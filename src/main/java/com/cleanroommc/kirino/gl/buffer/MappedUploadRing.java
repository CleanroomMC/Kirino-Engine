package com.cleanroommc.kirino.gl.buffer;

import com.cleanroommc.kirino.gl.GLFence;
import com.cleanroommc.kirino.gl.buffer.view.SSBOView;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;

import static com.cleanroommc.kirino.gl.buffer.meta.MapBufferAccessBit.*;

public final class MappedUploadRing implements AutoCloseable {

    public static final class Slot {

        private final GLFence fence = new GLFence();
        private final SSBOView buffer = new SSBOView(new GLBuffer(true), true);
        public final ByteBuffer bytes;
        public final IntBuffer words;

        private Slot(int size) {
            buffer.allocPersistent(size, WRITE_BIT, MAP_PERSISTENT_BIT, MAP_COHERENT_BIT);
            buffer.mapPersistent(0, size, WRITE_BIT, MAP_PERSISTENT_BIT, MAP_COHERENT_BIT);
            bytes = buffer.getPersistentMappedBuffer().orElseThrow();
            words = bytes.asIntBuffer();
        }

        private void release() {
            try {
                fence.discard();
                buffer.unmapPersistent();
            } finally {
                buffer.buffer.disposeManually();
            }
        }

        public int id() {
            return buffer.bufferID;
        }
    }

    private final Slot[] slots;
    private int cursor;
    private boolean writing;
    private boolean closed;

    public MappedUploadRing(int count, int bytes) {
        Preconditions.checkArgument(count > 0 && bytes > 0,
                "Expected a positive slot count and size.");

        slots = new Slot[count];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new Slot(bytes);
        }
    }

    @NonNull
    public Slot acquire() {
        Preconditions.checkState(!closed, "Upload ring has been closed.");
        Preconditions.checkState(!writing, "An upload slot is already acquired.");

        var slot = slots[cursor];
        slot.fence.await();
        slot.bytes.clear();
        slot.words.clear();
        writing = true;
        return slot;
    }

    public void submit() {
        Preconditions.checkState(writing, "Acquire an upload slot before submitting it.");

        writing = false;
        slots[cursor].fence.begin();
        cursor = (cursor + 1) % slots.length;
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }

        closed = true;
        writing = false;
        RuntimeException failure = null;
        for (var slot : slots) {
            try {
                slot.release();
            } catch (RuntimeException cause) {
                if (failure == null) {
                    failure = cause;
                } else {
                    failure.addSuppressed(cause);
                }
            }
        }

        if (failure != null) {
            throw failure;
        }
    }
}
