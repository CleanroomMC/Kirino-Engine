package com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.buffer;

import com.google.common.base.Preconditions;

public final class MeshletBufferCapacity {

    private MeshletBufferCapacity() {
    }

    public static int maximumBytes(long deviceLimit) {
        Preconditions.checkArgument(deviceLimit >= 4, "Invalid GPU buffer limit \"deviceLimit\"=%s.", deviceLimit);

        return (int) (Math.min(deviceLimit, Integer.MAX_VALUE - 8L) & ~3L);
    }

    public static long requiredBytes(int meshletCount, int stride, int padding) {
        Preconditions.checkArgument(meshletCount >= 0 && stride > 0 && padding >= 0,
                "Invalid meshlet buffer layout or count.");

        return (long) meshletCount * stride + padding;
    }

    public static int checkedBytes(String name, int meshletCount, int stride, int padding, int maximum) {
        long required = requiredBytes(meshletCount, stride, padding);
        if (required > maximum) {
            throw new IllegalStateException(name + " capacity exceeded: meshlets=" + meshletCount
                    + ", requiredBytes=" + required + ", maxBytes=" + maximum + ".");
        }

        return (int) required;
    }
}
