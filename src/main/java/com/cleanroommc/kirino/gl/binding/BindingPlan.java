package com.cleanroommc.kirino.gl.binding;

import com.cleanroommc.anone.value.CanIgnoreReturnValue;
import com.cleanroommc.kirino.gl.GLDeviceInfo;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.cleanroommc.kirino.gl.shader.reflect.type.ArrayType;
import com.cleanroommc.kirino.gl.shader.reflect.type.ImageType;
import com.cleanroommc.kirino.gl.shader.reflect.type.SamplerType;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL41;

import java.util.*;

public final class BindingPlan {

    public enum Target {
        TEXTURE,
        IMAGE,
        UNIFORM,
        STORAGE
    }

    public record Limits(int textures, int images, int uniforms, int storage) {

        public Limits {
            Preconditions.checkArgument(textures >= 0 && images >= 0 && uniforms >= 0 && storage >= 0,
                    "Binding limits must be non-negative.");
        }

        @NonNull
        public static Limits of(@NonNull GLDeviceInfo device) {
            Preconditions.checkNotNull(device);

            return new Limits(
                    device.getMaxCombinedTextureUnits(),
                    device.getMaxImageUnits(),
                    device.getMaxUboBindings(),
                    device.getMaxSsboBindings());
        }

        int limit(Target target) {
            return switch (target) {
                case TEXTURE -> textures;
                case IMAGE -> images;
                case UNIFORM -> uniforms;
                case STORAGE -> storage;
            };
        }
    }

    public record Key(@NonNull Target target, @NonNull String name) {

        public Key {
            Preconditions.checkNotNull(target);
            Preconditions.checkArgument(!Preconditions.checkNotNull(name).isBlank(), "Binding name must not be blank.");
        }
    }

    public static final class Slot {

        public final Key key;
        public final int unit;
        public final int count;
        final int offset;
        private final int[] widths;

        private Slot(Usage usage, int unit, int offset) {
            key = usage.key;
            count = usage.count;
            widths = usage.widths.clone();
            this.unit = unit;
            this.offset = offset;
        }

        public int countAt(int step) {
            return widths[Preconditions.checkElementIndex(step, widths.length)];
        }
    }

    private static final class Usage {

        final Key key;
        final int[] widths;
        int count;
        int fixed = -1;
        int first = Integer.MAX_VALUE;
        int end;

        Usage(Key key, int stepCount) {
            this.key = key;
            widths = new int[stepCount];
        }

        void add(int step, int width) {
            widths[step] = Math.max(widths[step], width);
            count = Math.max(count, width);
            first = Math.min(first, step);
            end = Math.max(end, step + 1);
        }
    }

    public static final class Builder {

        private final Limits limits;
        private final int stepCount;
        private final Map<Key, Usage> usage = new HashMap<>();
        private final EnumMap<Target, BitSet> reserved = new EnumMap<>(Target.class);

        public Builder(@NonNull Limits limits, int stepCount) {
            Preconditions.checkNotNull(limits);

            this.limits = limits;
            Preconditions.checkArgument(stepCount > 0, "Expected a positive step count.");

            this.stepCount = stepCount;
            for (Target target : Target.values()) {
                reserved.put(target, new BitSet());
            }
        }

        @CanIgnoreReturnValue
        @NonNull
        public Builder reserve(@NonNull Target target, int start, int count) {
            Preconditions.checkNotNull(target);
            Preconditions.checkArgument(start >= 0 && count > 0 && start <= limits.limit(target) - count,
                    "Reserved range exceeds the %s binding limit.", target);

            reserved.get(target).set(start, start + count);
            return this;
        }

        @CanIgnoreReturnValue
        @NonNull
        public Builder use(int step, @NonNull Key key, int count) {
            Preconditions.checkElementIndex(step, stepCount);
            Preconditions.checkNotNull(key);
            Preconditions.checkArgument(count > 0, "Binding width must be positive.");

            usage.computeIfAbsent(key, k -> new Usage(k, stepCount)).add(step, count);
            return this;
        }

        @CanIgnoreReturnValue
        @NonNull
        public Builder pin(@NonNull Key key, int unit) {
            Preconditions.checkNotNull(key);
            Preconditions.checkElementIndex(unit, limits.limit(key.target));

            Usage entry = usage.computeIfAbsent(key, k -> new Usage(k, stepCount));
            Preconditions.checkArgument(entry.fixed < 0 || entry.fixed == unit, "Conflicting units for %s.", key);

            entry.fixed = unit;
            return this;
        }

        @CanIgnoreReturnValue
        @NonNull
        public Builder reflect(int step, @NonNull ShaderProgram program) {
            Preconditions.checkElementIndex(step, stepCount);

            visit(Preconditions.checkNotNull(program), (key, count) -> use(step, key, count));
            return this;
        }

        private int place(Usage entry, Map<Key, Slot> slots) {
            Target target = entry.key.target;
            BitSet occupied = (BitSet) reserved.get(target).clone();
            for (Slot other : slots.values()) {
                Usage live = usage.get(other.key);
                if (other.key.target == target && live.first < entry.end && entry.first < live.end) {
                    occupied.set(other.unit, other.unit + other.count);
                }
            }

            int unit = Math.max(0, entry.fixed);
            int last = limits.limit(target) - entry.count;
            while (unit <= last) {
                int collision = occupied.nextSetBit(unit);
                if (collision < 0 || collision >= unit + entry.count) {
                    return unit;
                }

                Preconditions.checkState(entry.fixed < 0, "Pinned binding %s conflicts at unit %s.", entry.key, collision);

                unit = occupied.nextClearBit(collision);
            }
            return -1;
        }

        private boolean assign(List<Usage> order, Map<Key, Slot> slots, int offset) {
            for (Usage entry : order) {
                int unit = place(entry, slots);
                if (unit < 0) {
                    return false;
                }

                slots.put(entry.key, new Slot(entry, unit, offset));
                offset = Math.addExact(offset, entry.count);
            }
            return true;
        }

        @NonNull
        public BindingPlan build() {
            Map<Key, Slot> slots = new HashMap<>();
            int offset = 0;

            for (Target target : Target.values()) {
                List<Usage> order = new ArrayList<>();
                int size = 0;
                for (Usage entry : usage.values()) {
                    if (entry.key.target == target) {
                        Preconditions.checkState(entry.count != 0, "Pinned binding %s is never used.", entry.key);

                        order.add(entry);
                        size = Math.addExact(size, entry.count);
                    }
                }

                Comparator<Usage> pinned = Comparator.comparing(u -> u.fixed < 0);
                Comparator<Usage> chronological = Comparator.comparingInt((Usage u) -> u.first)
                        .thenComparingInt(u -> -u.count)
                        .thenComparingInt(u -> -u.end)
                        .thenComparing(u -> u.key.name);

                order.sort(pinned.thenComparing(chronological));
                if (!assign(order, slots, offset)) {
                    slots.keySet().removeIf(key -> key.target == target);
                    order.sort(pinned.thenComparingInt(u -> -u.count).thenComparingInt(u -> u.first - u.end).thenComparing(chronological));
                    Preconditions.checkState(assign(order, slots, offset),
                            "Cannot place %s bindings within the limit of %s units.", target, limits.limit(target));
                }

                offset = Math.addExact(offset, size);
            }

            Slot[][] steps = new Slot[stepCount][];
            Comparator<Slot> byUnit = Comparator.comparing((Slot s) -> s.key.target).thenComparingInt(s -> s.unit);
            for (int i = 0; i < steps.length; i++) {
                int step = i;
                steps[i] = slots.values().stream()
                        .filter(s -> s.countAt(step) != 0)
                        .sorted(byUnit)
                        .toArray(Slot[]::new);
            }

            return new BindingPlan(Map.copyOf(slots), steps, offset);
        }
    }

    private interface Visitor {
        void accept(Key key, int count);
    }

    private static void visit(ShaderProgram program, Visitor visitor) {
        var reflection = program.refl();

        for (var block : reflection.storageBlocks()) {
            visitor.accept(new Key(Target.STORAGE, block.name()), 1);
        }

        for (var block : reflection.uniformBlocks()) {
            visitor.accept(new Key(Target.UNIFORM, block.name()), 1);
        }

        for (var uniform : reflection.uniforms()) {
            var type = uniform.type() instanceof ArrayType array ? array.elementType() : uniform.type();
            if (type instanceof SamplerType || type instanceof ImageType) {
                String name = uniform.name();
                if (name.endsWith("[0]")) {
                    name = name.substring(0, name.length() - 3);
                }
                visitor.accept(new Key(type instanceof SamplerType ? Target.TEXTURE : Target.IMAGE, name), uniform.boundUnits().size());
            }
        }
    }

    private final Map<Key, Slot> slots;
    private final Slot[][] steps;
    private final Slot[] byOffset;
    private final int[] widths = new int[Target.values().length];
    final int size;

    private BindingPlan(Map<Key, Slot> slots, Slot[][] steps, int size) {
        this.slots = slots;
        this.steps = steps;
        this.size = size;
        byOffset = new Slot[size];
        for (Slot slot : slots.values()) {
            byOffset[slot.offset] = slot;
            int target = slot.key.target.ordinal();
            widths[target] = Math.max(widths[target], slot.unit + slot.count);
        }
    }

    @NonNull
    public Slot slot(@NonNull Key key) {
        Slot slot = slots.get(Preconditions.checkNotNull(key));
        Preconditions.checkArgument(slot != null, "Unknown binding %s.", key);

        return slot;
    }

    @NonNull
    public Slot slot(@NonNull Target target, @NonNull String name) {
        return slot(new Key(target, name));
    }

    public boolean owns(@NonNull Slot slot) {
        Preconditions.checkNotNull(slot);

        return slot.offset < size && byOffset[slot.offset] == slot;
    }

    public int width(@NonNull Target target) {
        return widths[Preconditions.checkNotNull(target).ordinal()];
    }

    @NonNull
    public List<Slot> slots(int step) {
        return List.of(step(step));
    }

    Slot[] step(int step) {
        return steps[Preconditions.checkElementIndex(step, steps.length)];
    }

    /**
     * Apply after link and after external changes to a program's block bindings or uniforms.
     */
    public void install(int step, @NonNull ShaderProgram program) {
        Preconditions.checkElementIndex(step, steps.length);

        visit(Preconditions.checkNotNull(program), (key, count) -> {
            Slot slot = slot(key);
            Preconditions.checkArgument(count <= slot.countAt(step),
                    "Resource %s is outside the plan for step %s.", key, step);

            switch (key.target) {
                case UNIFORM -> program.setUniformBlockBinding(key.name, slot.unit);
                case STORAGE -> program.setStorageBlockBinding(key.name, slot.unit);
                case TEXTURE, IMAGE -> {
                    int[] units = new int[count];
                    Arrays.setAll(units, i -> slot.unit + i);
                    GL41.glProgramUniform1iv(program.getProgramID(), program.uniformLocation(key.name), units);
                }
            }
        });
    }
}
