package com.cleanroommc.kirino.engine.render.core.pipeline;

import com.cleanroommc.anone.lifecycle.MustNotClose;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugFrame;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugResource;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugRuntime;
import com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys;
import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeCheckpoint;
import com.cleanroommc.kirino.engine.semantic.KnowledgeKey;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.GLDeviceInfo;
import com.cleanroommc.kirino.gl.binding.BindingPlan;
import com.cleanroommc.kirino.gl.binding.BindingSet;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class FrameBindings implements AutoCloseable {

    private record Unit(BindingPlan.Slot slot, int element, KnowledgeKey<BindingSet.Resource> key) {
    }

    private final class Stage {

        private final int step;
        private final boolean traced;
        private final Unit[] units;
        private final List<KnowledgeKey<?>> claims;
        private final KnowledgeCheckpoint checkpoint = new KnowledgeCheckpoint();

        Stage(int step) {
            this.step = step;
            var entries = new ArrayList<Unit>();
            boolean trace = false;
            for (var slot : plan.slots(step)) {
                trace |= slot.key.equals(ShaderDebugResource.KEY);
                for (int i = 0; i < slot.countAt(step); i++) {
                    var key = GLKnowledgeKeys.binding(slot.key.target(), slot.unit + i);
                    entries.add(new Unit(slot, i, key));
                    invalidate.unknown(key);
                }
            }
            traced = trace;
            units = entries.toArray(Unit[]::new);
            var claims = new KnowledgeKey<?>[units.length + 1];
            claims[0] = GLKnowledgeKeys.SHADER_PROGRAM;
            for (int i = 0; i < units.length; i++) {
                claims[i + 1] = units[i].key;
            }
            this.claims = List.of(claims);
        }

        ClaimedScopeHandle bind(ShaderProgram program) {
            int id = program.getProgramID();
            boolean use = !knowledge.matches(GLKnowledgeKeys.SHADER_PROGRAM, id);
            checkpoint.know(GLKnowledgeKeys.SHADER_PROGRAM, id);
            for (Unit unit : units) {
                var resource = resources.get(unit.slot, unit.element);
                checkpoint.know(unit.key, resource);
                if (!knowledge.matches(unit.key, resource)) {
                    resources.reportMutation(unit.slot.key.target(), unit.slot.unit + unit.element, 1);
                }
            }
            knowledge.commit(checkpoint);
            try {
                if (use) {
                    program.use();
                }
                resources.apply(step);
                if (traced && debug != null) {
                    debug.beforeProgram();
                }
            } catch (Throwable failure) {
                reportMutation(false);
                throw failure;
            }
            return knowledge.claim(claims);
        }
    }

    public final BindingPlan plan;
    public final BindingSet resources;
    public final ShaderDebugFrame debugFrame = new ShaderDebugFrame();
    private final KnowledgeRuntime knowledge;
    private final KnowledgeCheckpoint invalidate = new KnowledgeCheckpoint().unknown(GLKnowledgeKeys.SHADER_PROGRAM);
    private final Map<ShaderProgram, Stage> stages = new IdentityHashMap<>();
    private final @Nullable ShaderDebugRuntime debug;
    private long revision;
    private boolean closed;

    public FrameBindings(
            @NonNull GLDeviceInfo device,
            @NonNull List<@NonNull ShaderProgram> programs,
            @NonNull KnowledgeRuntime knowledge) {

        Preconditions.checkNotNull(device);
        Preconditions.checkNotNull(programs);
        Preconditions.checkNotNull(knowledge);

        this.knowledge = knowledge;
        var limits = BindingPlan.Limits.of(device);
        var builder = new BindingPlan.Builder(limits, programs.size()).reserve(BindingPlan.Target.TEXTURE, 0, 3);
        for (int step = 0; step < programs.size(); step++) {
            var program = programs.get(step);
            Preconditions.checkNotNull(program);

            builder.reflect(step, program);
        }
        plan = builder.build();
        for (int step = 0; step < programs.size(); step++) {
            var program = programs.get(step);
            if (!stages.containsKey(program)) {
                stages.put(program, new Stage(step));
            }
        }
        install();

        debug = stages.values().stream().anyMatch(stage -> stage.traced)
                ? new ShaderDebugRuntime(device, debugFrame)
                : null;

        resources = new BindingSet(plan);
        if (debug != null) {
            resources.set(plan.slot(ShaderDebugResource.KEY), debug.bufferId());
        }
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            try (debug) {
                knowledge.commit(invalidate);
            }
        }
    }

    @NonNull
    public KnowledgeRuntime knowledge() {
        return knowledge;
    }

    @MustNotClose
    @Nullable
    public ShaderDebugRuntime debug() {
        return debug;
    }

    public boolean requiresExecution(@NonNull ShaderType stage, int tag) {
        Preconditions.checkNotNull(stage);

        return debug != null && debug.requiresExecution(stage, tag);
    }

    public long revision() {
        return revision;
    }

    private void install() {
        stages.forEach((program, stage) -> plan.install(stage.step, program));
        revision++;
    }

    @NonNull
    public ClaimedScopeHandle bind(@NonNull ShaderProgram program) {
        Preconditions.checkState(!closed, "Frame bindings have been closed.");
        Preconditions.checkNotNull(program);

        var stage = stages.get(program);
        Preconditions.checkArgument(stage != null, "Program has no binding plan.");

        return stage.bind(program);
    }

    public void reportMutation(BindingPlan.@NonNull Slot @NonNull ... slots) {
        Preconditions.checkState(!closed, "Frame bindings have been closed.");
        Preconditions.checkNotNull(slots);

        var changes = new KnowledgeCheckpoint();
        for (var slot : slots) {
            Preconditions.checkArgument(plan.owns(slot), "Binding belongs to another plan.");

            invalidate(changes, slot.key.target(), slot.unit, slot.count);
        }

        knowledge.commit(changes);
        for (var slot : slots) {
            resources.reportMutation(slot);
        }
    }

    public void reportMutation(BindingPlan.@NonNull Target target, int unit, int count) {
        Preconditions.checkState(!closed, "Frame bindings have been closed.");
        Preconditions.checkNotNull(target);
        Preconditions.checkArgument(unit >= 0 && count >= 0, "Expected a non-negative unit range.");

        var changes = new KnowledgeCheckpoint();
        invalidate(changes, target, unit, count);
        knowledge.commit(changes);
        resources.reportMutation(target, unit, count);
    }

    private void invalidate(KnowledgeCheckpoint changes, BindingPlan.Target target, int unit, int count) {
        int width = Math.min(count, plan.width(target) - unit);
        for (int i = 0; i < width; i++) {
            changes.unknown(GLKnowledgeKeys.binding(target, unit + i));
        }
    }

    public void reportMutation(boolean programBindingsChanged) {
        Preconditions.checkState(!closed, "Frame bindings have been closed.");

        knowledge.commit(invalidate);
        resources.reportMutation();
        if (programBindingsChanged) {
            install();
        }
    }
}
