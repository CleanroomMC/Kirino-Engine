package com.cleanroommc.kirino.gl.binding;

import com.cleanroommc.kirino.gl.binding.BindingPlan.Slot;
import com.cleanroommc.kirino.gl.binding.BindingPlan.Target;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL42;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GL44;
import org.lwjgl.system.MemoryStack;

import java.nio.IntBuffer;
import java.util.Arrays;

/**
 * One set per context. Must invalidate affected units after external GL calls.
 */
public final class BindingSet {

    public record Image(int level, boolean layered, int layer, int access, int format) {
    }

    public record Resource(int name, int sampler, @Nullable Image image) {
    }

    private final BindingPlan plan;
    private final Resource[] resources;
    private final Resource[][] applied = new Resource[Target.values().length][];

    public BindingSet(@NonNull BindingPlan plan) {
        Preconditions.checkNotNull(plan);

        this.plan = plan;
        resources = new Resource[plan.size];
        for (Target target : Target.values()) {
            applied[target.ordinal()] = new Resource[plan.width(target)];
        }
    }

    @NonNull
    public Resource get(@NonNull Slot slot, int element) {
        Resource resource = resources[index(slot, element)];
        Preconditions.checkState(resource != null,
                "Missing resource for %s.", slot.key);

        return resource;
    }

    public void set(@NonNull Slot slot, int name) {
        set(slot, 0, name, 0);
    }

    public void set(@NonNull Slot slot, int element, int name, int sampler) {
        int index = index(slot, element);
        Preconditions.checkArgument(slot.key.target() != Target.IMAGE, "Use setImage for image bindings.");
        Preconditions.checkArgument(sampler == 0 || slot.key.target() == Target.TEXTURE,
                "Samplers require a texture binding.");

        Resource current = resources[index];
        if (current == null || current.name != name || current.sampler != sampler) {
            resources[index] = new Resource(name, sampler, null);
        }
    }

    public void setImage(@NonNull Slot slot, int element, int texture, @NonNull Image image) {
        int index = index(slot, element);
        Preconditions.checkNotNull(image);
        Preconditions.checkArgument(slot.key.target() == Target.IMAGE, "Expected an image binding.");

        Resource current = resources[index];
        if (current == null || current.name != texture || !image.equals(current.image)) {
            resources[index] = new Resource(texture, 0, image);
        }
    }

    public void swap(@NonNull Slot first, @NonNull Slot second) {
        int a = index(first, 0);
        int b = index(second, 0);
        Preconditions.checkArgument(first.key.target() == second.key.target() && first.count == second.count,
                "Temporal bindings must have the same target and width.");

        for (int i = 0; i < first.count; i++, a++, b++) {
            Resource firstResource = resources[a];
            resources[a] = resources[b];
            resources[b] = firstResource;
        }
    }

    private int index(Slot slot, int element) {
        Preconditions.checkArgument(plan.owns(slot), "Binding belongs to another plan.");

        return slot.offset + Preconditions.checkElementIndex(element, slot.count);
    }

    public void reportMutation() {
        for (Resource[] state : applied) {
            Arrays.fill(state, null);
        }
    }

    public void reportMutation(@NonNull Slot slot) {
        index(slot, 0);
        reportMutation(slot.key.target(), slot.unit, slot.count);
    }

    public void reportMutation(@NonNull Target target, int unit, int count) {
        Resource[] state = applied[Preconditions.checkNotNull(target).ordinal()];
        Preconditions.checkArgument(unit >= 0 && count >= 0, "Expected a non-negative unit range.");

        if (unit < state.length) {
            Arrays.fill(state, unit, unit + Math.min(count, state.length - unit), null);
        }
    }

    public int apply(int step) {
        int textures = plan.width(Target.TEXTURE);
        int width = Math.max(textures, Math.max(plan.width(Target.UNIFORM), plan.width(Target.STORAGE)));

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer batch = stack.mallocInt(width);
            IntBuffer samplerBatch = stack.mallocInt(textures);
            return bind(step, batch, samplerBatch);
        } catch (Throwable failure) {
            reportMutation();
            throw failure;
        }
    }

    private int bind(int step, IntBuffer batch, IntBuffer samplerBatch) {
        Target target = null;
        int start = 0;
        int calls = 0;

        for (Slot slot : plan.step(step)) {
            Target next = slot.key.target();
            Resource[] state = applied[next.ordinal()];
            int count = slot.countAt(step);
            for (int i = 0; i < count; i++) {
                int index = slot.offset + i;
                int unit = slot.unit + i;
                Resource resource = resources[index];
                Preconditions.checkState(resource != null, "Missing resource for %s.", slot.key);

                if (resource == state[unit]) {
                    continue;
                }

                if (target != next || unit != start + batch.position()) {
                    calls += flush(target, start, batch, samplerBatch);
                    target = next;
                    start = unit;
                }

                if (next == Target.IMAGE) {
                    Image image = resource.image;
                    GL42.glBindImageTexture(unit, resource.name, image.level, image.layered,
                            image.layer, image.access, image.format);
                    calls++;
                } else {
                    batch.put(resource.name);
                    if (next == Target.TEXTURE) {
                        samplerBatch.put(resource.sampler);
                    }
                }

                state[unit] = resource;
            }
        }

        return calls + flush(target, start, batch, samplerBatch);
    }

    private static int flush(Target target, int start, IntBuffer batch, IntBuffer samplerBatch) {
        if (batch.position() == 0) {
            return 0;
        }

        batch.flip();
        switch (target) {
            case UNIFORM -> GL44.glBindBuffersBase(GL31.GL_UNIFORM_BUFFER, start, batch);
            case STORAGE -> GL44.glBindBuffersBase(GL43.GL_SHADER_STORAGE_BUFFER, start, batch);
            case TEXTURE -> {
                GL44.glBindTextures(start, batch);
                GL44.glBindSamplers(start, samplerBatch.flip());
                samplerBatch.clear();
            }
            case IMAGE -> throw new AssertionError();
        }
        batch.clear();

        return target == Target.TEXTURE ? 2 : 1;
    }
}
