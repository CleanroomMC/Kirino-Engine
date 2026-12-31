package com.cleanroommc.kirino.engine.render.core.pipeline;

import com.cleanroommc.kirino.engine.semantic.ClaimedScopeHandle;
import com.cleanroommc.kirino.engine.semantic.KnowledgeKey;
import com.cleanroommc.kirino.engine.semantic.KnowledgeRuntime;
import com.cleanroommc.kirino.gl.framebuffer.Framebuffer;
import com.google.common.base.Preconditions;
import org.joml.Vector4i;
import org.jspecify.annotations.NonNull;
import org.lwjgl.opengl.GL11;

import java.util.List;

import static com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys.*;

public final class FramebufferBinding {

    private static final List<KnowledgeKey<?>> TARGET = List.of(FBO_DRAW, FBO_READ, VIEWPORT);
    private static final List<KnowledgeKey<?>> DRAW = List.of(FBO_DRAW, VIEWPORT);

    private FramebufferBinding() {
    }

    public static void bind(@NonNull KnowledgeRuntime knowledge, int framebuffer, int width, int height) {
        apply(knowledge, framebuffer, width, height, true);
    }

    @NonNull
    public static ClaimedScopeHandle claim(@NonNull KnowledgeRuntime knowledge) {
        return Preconditions.checkNotNull(knowledge).claim(TARGET);
    }

    static ClaimedScopeHandle draw(KnowledgeRuntime knowledge, int framebuffer, int width, int height) {
        apply(knowledge, framebuffer, width, height, false);
        return knowledge.claim(DRAW);
    }

    private static void apply(KnowledgeRuntime knowledge, int framebuffer, int width, int height, boolean read) {
        Preconditions.checkNotNull(knowledge);

        var viewport = new Vector4i(0, 0, width, height);
        boolean bindDraw = !knowledge.matches(FBO_DRAW, framebuffer);
        boolean bindRead = read && !knowledge.matches(FBO_READ, framebuffer);
        boolean resize = !knowledge.matches(VIEWPORT, viewport);
        if (!bindDraw && !bindRead && !resize) {
            return;
        }

        knowledge.commit(cp -> {
            if (bindDraw) {
                cp.know(FBO_DRAW, framebuffer);
            }
            if (bindRead) {
                cp.know(FBO_READ, framebuffer);
            }
            if (resize) {
                cp.know(VIEWPORT, viewport);
            }
        });

        if (bindDraw && bindRead) {
            Framebuffer.bind(framebuffer);
        } else if (bindDraw) {
            Framebuffer.bindDraw(framebuffer);
        } else if (bindRead) {
            Framebuffer.bindRead(framebuffer);
        }

        if (resize) {
            GL11.glViewport(0, 0, width, height);
        }
    }
}
