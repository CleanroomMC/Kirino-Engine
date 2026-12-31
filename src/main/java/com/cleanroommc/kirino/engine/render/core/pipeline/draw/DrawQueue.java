package com.cleanroommc.kirino.engine.render.core.pipeline.draw;

import com.cleanroommc.anone.lifecycle.MustNotClose;
import com.cleanroommc.anone.value.CanIgnoreReturnValue;
import com.cleanroommc.kirino.config.KirinoConfig;
import com.cleanroommc.kirino.engine.render.core.pipeline.draw.cmd.LowLevelDC;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;

public final class DrawQueue {

    private final ArrayDeque<LowLevelDC> commands = new ArrayDeque<>();
    private final ArrayList<LowLevelDC> batch = new ArrayList<>();

    public void enqueue(@NonNull LowLevelDC command) {
        Preconditions.checkNotNull(command);

        commands.addLast(command);
    }

    @Nullable
    public LowLevelDC dequeue() {
        return commands.pollFirst();
    }

    public void clear() {
        LowLevelDC item;
        while ((item = commands.pollFirst()) != null) {
            item.recycle();
        }
        for (var unit : batch) {
            unit.recycle();
        }
        batch.clear();
    }

    @CanIgnoreReturnValue
    @NonNull
    public DrawQueue sort(@NonNull DrawQueuePolicy policy) {
        Preconditions.checkNotNull(policy);

        if (policy.allowsReordering() && commands.size() > 1) {
            while (!commands.isEmpty()) {
                batch.add(commands.removeFirst());
            }
            batch.sort(policy.comparator());
            commands.addAll(batch);
            batch.clear();
        }
        return this;
    }

    @CanIgnoreReturnValue
    @NonNull
    public DrawQueue simplify(@MustNotClose @NonNull IndirectDrawBufferGenerator generator) {
        Preconditions.checkNotNull(generator);

        int limit = Math.max(1, KirinoConfig.NEEDS_RESTART.maxMultiDrawIndirectUnitCount);
        for (int remaining = commands.size(); remaining > 0; remaining--) {
            var command = commands.removeFirst();
            if (command.type != LowLevelDC.DrawType.MULTI_ELEMENTS_INDIRECT_UNIT) {
                commands.addLast(command);
                continue;
            }

            batch.add(command);
            while (remaining > 1 && batch.size() < limit && compatible(command, commands.getFirst())) {
                batch.add(commands.removeFirst());
                remaining--;
            }
            commands.addLast(generator.generate(batch, command.vao, command.mode, command.elementType));
            batch.clear();
        }
        return this;
    }

    private static boolean compatible(LowLevelDC first, LowLevelDC next) {
        return next.type == LowLevelDC.DrawType.MULTI_ELEMENTS_INDIRECT_UNIT && first.vao == next.vao
                && first.mode == next.mode && first.elementType == next.elementType;
    }
}
