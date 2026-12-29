package com.cleanroommc.kirino.engine.render.core.debug.shader;

import com.cleanroommc.kirino.engine.render.core.debug.data.DebugDataService;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugProtocol.Filter;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugResource.Capture;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class ShaderDebugFrame implements DebugDataService {

    private volatile Filter filter = Filter.DEFAULT;
    private volatile @Nullable Capture latest;
    private volatile boolean active;

    @Override
    public boolean isActive() {
        return active;
    }

    public void setFilter(@NonNull Filter filter) {
        Preconditions.checkNotNull(filter);

        this.filter = filter;
    }

    @NonNull
    public Filter filter() {
        return filter;
    }

    @Nullable
    public Capture latest() {
        return latest;
    }

    void activate() {
        active = true;
    }

    void publish(Capture capture) {
        latest = capture;
    }

    void deactivate() {
        active = false;
        latest = null;
        filter = Filter.DEFAULT;
    }
}
