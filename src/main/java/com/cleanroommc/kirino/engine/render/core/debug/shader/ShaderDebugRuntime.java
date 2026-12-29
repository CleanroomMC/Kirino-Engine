package com.cleanroommc.kirino.engine.render.core.debug.shader;

import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugProtocol.Filter;
import com.cleanroommc.kirino.gl.GLDeviceInfo;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;

public final class ShaderDebugRuntime implements AutoCloseable {

    private final ShaderDebugResource resource;
    private final ShaderDebugFrame frame;
    private boolean written;
    private boolean closed;

    public ShaderDebugRuntime(@NonNull GLDeviceInfo device, @NonNull ShaderDebugFrame frame) {
        Preconditions.checkNotNull(device);
        Preconditions.checkNotNull(frame);
        Preconditions.checkState(!frame.isActive(), "The debug service already has a producer.");

        resource = new ShaderDebugResource(4096, device, 3);
        this.frame = frame;
        frame.activate();
    }

    public int bufferId() {
        return resource.bufferId();
    }

    public void beginFrame() {
        poll();
        resource.beginFrame(frame.filter());
        written = false;
    }

    public void beforeProgram() {
        if (resource.recording() == null) {
            return;
        }

        if (written) {
            GL42.glMemoryBarrier(GL43.GL_SHADER_STORAGE_BARRIER_BIT);
        }
        written = true;
    }

    public boolean requiresExecution(@NonNull ShaderType stage, int tag) {
        Preconditions.checkNotNull(stage);

        var recording = resource.recording();
        return recording != null && !recording.equals(Filter.DEFAULT)
                && (recording.stage() == null || recording.stage() == stage)
                && (recording.tag() == ShaderDebugProtocol.ANY || recording.tag() == tag);
    }

    public void endFrame() {
        resource.end();
    }

    public void abortFrame() {
        resource.abort();
    }

    public void poll() {
        ShaderDebugResource.Capture capture;
        while ((capture = resource.poll()) != null) {
            frame.publish(capture);
        }
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            frame.deactivate();
            resource.close();
        }
    }
}
