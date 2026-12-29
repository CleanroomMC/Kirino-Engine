package com.cleanroommc.kirino.engine.render.core.debug.shader;

import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class ShaderDebugProtocol {

    public static final String MODULE = "kirino_debug";
    public static final String ENABLED_FEATURE = "KIRINO_TRACE";
    public static final String DISABLED_FEATURE = "KIRINO_NO_TRACE";
    public static final String STORAGE_BLOCK = "KirinoEngine_Debug_KirinoTrace";
    public static final String STORAGE_SOURCE = "kirino:shaders/debug/storage.glsl";

    public static final int ANY = -1;
    public static final int COUNTERS = 1024;
    static final int STREAM_COUNTER = 0;
    static final int RECORD_COUNTER = 1;
    static final int FILTER_BYTES = 4 * Integer.BYTES;
    static final int HEADER = FILTER_BYTES + COUNTERS * Integer.BYTES;
    static final int STRIDE = 8 * Integer.BYTES;

    public record Filter(@Nullable ShaderType stage, int tag, int invocation) {

        public static final Filter DEFAULT = new Filter(null, ANY, 0);

        @NonNull
        public static Filter pixel(int tag, int x, int y, int width, int height) {
            Preconditions.checkElementIndex(x, width);
            Preconditions.checkElementIndex(y, height);

            return new Filter(ShaderType.FRAGMENT, tag, Math.addExact(Math.multiplyExact(y, width), x + 1));
        }
    }

    private ShaderDebugProtocol() {
    }
}
