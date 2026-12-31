package com.cleanroommc.test.kirino;

import com.cleanroommc.kirino.engine.render.core.gl.semantic.GLKnowledgeKeys;
import com.cleanroommc.kirino.engine.semantic.*;
import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

public class KnowledgeModelTest {

    private static final class Policy implements ViolationPolicy {

        @Override
        public void onViolation(@NonNull KnowledgeViolation violation) {
            switch (violation.kind()) {
                case REQUIRE_UNKNOWN -> throw new RuntimeException();
                case REQUIRE_MISMATCH -> throw new RuntimeException();
                case FROZEN_MUTATION -> throw new RuntimeException();
                case COMMIT_CONFLICT -> throw new RuntimeException();
            }
        }
    }

    @Test
    public void testFullUsage1() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 1));
        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertThrows(RuntimeException.class, () -> {
                glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 2));
            });
        }

        Assertions.assertDoesNotThrow(() -> {
            glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 2));
        });

        glKnowledge.require(GLKnowledgeKeys.VAO, 2);
    }

    @Test
    public void testFullUsage2() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 1));
        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertThrows(RuntimeException.class, () -> {
                glKnowledge.commit(cp -> cp.unknownDomain("gl"));
            });
        }

        Assertions.assertDoesNotThrow(() -> {
            glKnowledge.commit(cp -> cp.unknownDomain("gl"));
        });

        Assertions.assertThrows(RuntimeException.class, () -> {
            glKnowledge.requireKnown(GLKnowledgeKeys.VAO);
        });
    }

    @Test
    public void testUnknown() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        Assertions.assertThrows(RuntimeException.class, () -> {
            glKnowledge.requireKnown(GLKnowledgeKeys.VAO);
        });
    }

    @Test
    public void testNoCommitConflict1() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 1));
        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertDoesNotThrow(() -> {
                glKnowledge.commit(cp -> cp.know(GLKnowledgeKeys.VAO, 1));
            });
        }
    }

    @Test
    public void testNoCommitConflict2() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        glKnowledge.commit(cp -> cp.unknown(GLKnowledgeKeys.VAO));
        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertDoesNotThrow(() -> {
                glKnowledge.commit(cp -> cp.unknown(GLKnowledgeKeys.VAO));
            });
        }
    }

    @Test
    public void testNoCommitConflict3() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        glKnowledge.commit(cp -> cp.unknown(GLKnowledgeKeys.VAO));
        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertDoesNotThrow(() -> {
                glKnowledge.commit(cp -> cp.unknownDomain("gl"));
            });
        }
    }

    @Test
    public void testNoCommitConflict4() {
        KnowledgeSupervisor supervisor = new KnowledgeSupervisor(new Policy());
        KnowledgeRuntime glKnowledge = supervisor.access(KnowledgeOwner.of("kirino"));

        try (var ignored = glKnowledge.claim(GLKnowledgeKeys.VAO)) {
            Assertions.assertDoesNotThrow(() -> {
                glKnowledge.commit(cp -> cp.unknown(GLKnowledgeKeys.VAO));
            });
        }
    }

    @Test
    void testCheckpointAtomicity() {
        var supervisor = new KnowledgeSupervisor(new Policy());
        var producer = supervisor.access(KnowledgeOwner.of("renderer"));
        var consumer = supervisor.access(KnowledgeOwner.of("extension"));
        var checkpoint = new KnowledgeCheckpoint().know(GLKnowledgeKeys.VAO, 8).know(GLKnowledgeKeys.IDB, 9);
        producer.commit(checkpoint);
        var keys = checkpoint.keys();
        try (var ignored = producer.claim(keys)) {
            keys[0] = GLKnowledgeKeys.FBO_DRAW;
            var changes = new KnowledgeCheckpoint().know(GLKnowledgeKeys.FBO_DRAW, 1).know(GLKnowledgeKeys.VAO, 10);
            Assertions.assertThrows(RuntimeException.class, () -> consumer.commit(changes));
            Assertions.assertFalse(producer.matches(GLKnowledgeKeys.FBO_DRAW, 1));
            Assertions.assertTrue(consumer.matches(GLKnowledgeKeys.VAO, 8));
            Assertions.assertThrows(RuntimeException.class, () -> consumer.commit(cp -> cp.unknownDomain("gl")));
            consumer.require(GLKnowledgeKeys.IDB, 9);
        }

        consumer.commit(cp -> cp.unknownDomain("gl").know(GLKnowledgeKeys.VAO, 2));
        producer.require(GLKnowledgeKeys.VAO, 2);
        Assertions.assertFalse(producer.matches(GLKnowledgeKeys.IDB, 9));
    }

    @Test
    void testMultiDomainInvalidation() {
        var supervisor = new KnowledgeSupervisor(new Policy());
        var runtime = supervisor.access(KnowledgeOwner.of("test"));
        var a = KnowledgeKey.of("frame", "a", Integer.class);
        var b = KnowledgeKey.of("shaders", "b", Integer.class);
        var retained = KnowledgeKey.of("mc", "retained", Integer.class);
        var checkpoint = new KnowledgeCheckpoint().know(a, 1).know(b, 2).know(retained, 3);
        for (int i = 0; i < 40; i++) {
            checkpoint.know(KnowledgeKey.of("frame", "slot" + i, Integer.class), i);
        }
        checkpoint.know(KnowledgeKey.of("frame", "a", Integer.class), 4);
        Assertions.assertEquals(43, checkpoint.keys().length);
        runtime.commit(checkpoint);

        var clear = new KnowledgeCheckpoint().unknownDomain("frame").unknownDomain("shaders");
        var keys = new ArrayList<>(List.of(b, b));
        try (var ignored = runtime.claim(keys)) {
            keys.clear();
            Assertions.assertThrows(RuntimeException.class, () -> runtime.commit(clear));
            runtime.require(a, 4);
            runtime.require(b, 2);
        }

        runtime.commit(clear.know(a, 5));
        runtime.require(a, 5);
        runtime.require(retained, 3);
        Assertions.assertFalse(runtime.matches(b, 2));
        Assertions.assertThrows(RuntimeException.class, () -> runtime.requireKnown(
                KnowledgeKey.of("frame", "slot39", Integer.class)));
    }
}
