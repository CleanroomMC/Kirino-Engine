package com.cleanroommc.kirino.engine.render.core.debug.shader;

import com.cleanroommc.kirino.gl.GLDeviceInfo;
import com.cleanroommc.kirino.gl.GLFence;
import com.cleanroommc.kirino.gl.binding.BindingPlan;
import com.cleanroommc.kirino.gl.buffer.GLBuffer;
import com.cleanroommc.kirino.gl.buffer.view.SSBOView;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL42;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugProtocol.*;

public final class ShaderDebugResource implements AutoCloseable {

    public static final BindingPlan.Key KEY = new BindingPlan.Key(BindingPlan.Target.STORAGE, STORAGE_BLOCK);

    public record Sample(
            int stage,
            int tag,
            int invocation,
            float x,
            float y,
            float z,
            float w) {
    }

    public static final class Capture {

        private final long frameId;
        private final Filter filter;
        private final int[] counters;
        private final int capacity;
        private final int[] indices;
        private final List<Sample> samples;

        private Capture(long frameId, Filter filter, ByteBuffer data, int capacity) {
            this.frameId = frameId;
            this.filter = filter;
            this.capacity = capacity;
            counters = new int[COUNTERS];
            data.position(FILTER_BYTES).asIntBuffer().get(counters);

            var written = new ArrayList<Sample>();
            var slots = new IntArrayList();
            for (int i = 0; i < capacity; i++) {
                int base = HEADER + STRIDE * i;
                int stage = data.getInt(base);
                if (stage == 0) {
                    continue;
                }

                slots.add(i);
                written.add(new Sample(
                        stage,
                        data.getInt(base + 4),
                        data.getInt(base + 8),
                        data.getFloat(base + 16),
                        data.getFloat(base + 20),
                        data.getFloat(base + 24),
                        data.getFloat(base + 28)));
            }

            indices = slots.elements();
            samples = List.copyOf(written);
        }

        public long frameId() {
            return frameId;
        }

        @NonNull
        public Filter filter() {
            return filter;
        }

        public long counter(int index) {
            return Integer.toUnsignedLong(counters[Preconditions.checkElementIndex(index, COUNTERS)]);
        }

        public long streams() {
            return counter(STREAM_COUNTER);
        }

        public long attempted() {
            return counter(RECORD_COUNTER);
        }

        @Nullable
        public Sample recordAt(int index) {
            Preconditions.checkElementIndex(index, capacity);

            int offset = Arrays.binarySearch(indices, 0, samples.size(), index);
            return offset < 0 ? null : samples.get(offset);
        }

        @NonNull
        public List<Sample> samples() {
            return samples;
        }
    }

    private static final class Readback {

        private final SSBOView view = new SSBOView(new GLBuffer(true), true);
        private final GLFence fence = new GLFence();
        private long frameId;
        private Filter filter;

        private void release() {
            try {
                fence.discard();
            } finally {
                view.buffer.disposeManually();
            }
        }
    }

    private final SSBOView trace;
    private final Readback[] readbacks;
    private final ByteBuffer data;
    private final int capacity;
    private @Nullable Filter recording;
    private boolean closed;
    private int first;
    private int pending;
    private long frameId;

    public ShaderDebugResource(int capacity) {
        this(capacity, GLDeviceInfo.captureSnapshot());
    }

    public ShaderDebugResource(int capacity, @NonNull GLDeviceInfo device) {
        this(capacity, device, 1);
    }

    ShaderDebugResource(int capacity, GLDeviceInfo device, int readbackCount) {
        Preconditions.checkArgument(capacity > 0, "Trace capacity must be positive.");
        Preconditions.checkArgument(readbackCount > 0, "A trace needs at least one readback buffer.");

        int bytes = Math.addExact(HEADER, Math.multiplyExact(capacity, STRIDE));
        Preconditions.checkArgument(bytes <= Preconditions.checkNotNull(device).getMaxSsboBlockSize(),
            "Trace capacity exceeds the storage block limit.");

        this.capacity = capacity;
        readbacks = new Readback[readbackCount];
        trace = new SSBOView(new GLBuffer(true), true);
        trace.allocImmutable(bytes, 0);
        trace.clearUint0(0, HEADER);
        for (int i = 0; i < readbacks.length; i++) {
            readbacks[i] = new Readback();
            readbacks[i].view.allocImmutable(bytes, 0);
        }
        data = MemoryUtil.memAlloc(bytes);
    }

    public int bufferId() {
        Preconditions.checkState(!closed, "Trace resource has been closed.");

        return trace.bufferID;
    }

    public void begin(int tag, int invocation) {
        begin(null, tag, invocation);
    }

    public void begin(@Nullable ShaderType stage, int tag, int invocation) {
        Preconditions.checkState(pending < readbacks.length, "A trace is pending.");

        beginFrame(new Filter(stage, tag, invocation));
    }

    @Nullable
    Filter recording() {
        return recording;
    }

    void beginFrame(Filter filter) {
        Preconditions.checkState(!closed && recording == null,
            "A trace is active or the resource is closed.");

        int stage = filter.stage() == null ? ANY : filter.stage().glValue;
        data.clear().putInt(capacity).putInt(stage).putInt(filter.tag()).putInt(filter.invocation()).flip();
        GL42.glMemoryBarrier(GL42.GL_BUFFER_UPDATE_BARRIER_BIT);
        trace.clearSubData(GL30.GL_RGBA32UI, 0, FILTER_BYTES, GL30.GL_RGBA_INTEGER, GL11.GL_UNSIGNED_INT, data);
        trace.clearUint0(FILTER_BYTES, data.capacity() - FILTER_BYTES);
        frameId++;
        recording = filter;
    }

    public void end() {
        Preconditions.checkState(recording != null && !closed,
            "Begin a trace before ending it.");

        GL42.glMemoryBarrier(GL42.GL_BUFFER_UPDATE_BARRIER_BIT);
        if (pending < readbacks.length) {
            var slot = readbacks[(first + pending) % readbacks.length];
            trace.copyTo(slot.view, 0, 0, data.capacity());
            slot.fence.begin();
            slot.frameId = frameId;
            slot.filter = recording;
            pending++;
        }

        trace.clearUint0(0, Integer.BYTES);
        recording = null;
    }

    void abort() {
        if (recording != null && !closed) {
            GL42.glMemoryBarrier(GL42.GL_BUFFER_UPDATE_BARRIER_BIT);
            trace.clearUint0(0, Integer.BYTES);
            recording = null;
        }
    }

    public boolean pending() {
        return pending > 0;
    }

    @Nullable
    public Capture poll() {
        Preconditions.checkState(!closed, "Trace resource has been closed.");

        var slot = readbacks[first];
        if (!pending() || !slot.fence.ready()) {
            return null;
        }

        first = (first + 1) % readbacks.length;
        pending--;
        slot.view.downloadBySubData(0, data.clear());
        return new Capture(slot.frameId, slot.filter, data, capacity);
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            pending = 0;
            recording = null;
            MemoryUtil.memFree(data);
            releaseBuffers();
        }
    }

    private void releaseBuffers() {
        for (var slot : readbacks) {
            if (slot != null) {
                slot.release();
            }
        }
        trace.buffer.disposeManually();
    }
}
