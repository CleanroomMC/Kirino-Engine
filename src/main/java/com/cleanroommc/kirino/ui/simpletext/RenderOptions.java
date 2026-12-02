package com.cleanroommc.kirino.ui.simpletext;

import com.cleanroommc.kirino.ui.simpletext.sdf.SDFEdgeMode;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

/**
 * @param smoothingScale Antialiasing width multiplier: 1 preserves the original width,
 *                       smaller values sharpen edges, larger values soften them
 * @param vanillaShadow Vanilla looking font shadow or modern looking font shadow
 */
public record RenderOptions(
    @NonNull SDFEdgeMode edgeMode,
    float smoothingScale,
    boolean vanillaShadow) {

    public static final RenderOptions DEFAULT = new RenderOptions(
        SDFEdgeMode.SMOOTH,
        1.0f,
        true);

    public RenderOptions {
        Preconditions.checkNotNull(edgeMode);
        Preconditions.checkArgument(Float.isFinite(smoothingScale) && smoothingScale > 0,
                "Argument \"smoothingScale\" must be finite and positive.");
    }
}
