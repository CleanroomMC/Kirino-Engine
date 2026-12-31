package com.cleanroommc.kirino.engine.semantic;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class KnowledgeSupervisor {

    private static final class Entry {

        final KnowledgeKey<?> key;
        @Nullable Object value;
        int claims;

        Entry(KnowledgeKey<?> key) {
            this.key = key;
        }
    }

    private final Map<KnowledgeKey<?>, Entry> knowledge = new HashMap<>();
    private final Map<String, List<Entry>> domains = new HashMap<>();
    private final ViolationPolicy violationPolicy;

    public KnowledgeSupervisor(@NonNull ViolationPolicy violationPolicy) {
        Preconditions.checkNotNull(violationPolicy);

        this.violationPolicy = violationPolicy;
    }

    @NonNull
    public KnowledgeRuntime access(@NonNull KnowledgeOwner owner) {
        Preconditions.checkNotNull(owner);

        return new Access(this, owner);
    }

    private Entry entry(KnowledgeKey<?> key) {
        Entry current = knowledge.get(key);
        if (current == null) {
            current = new Entry(key);
            knowledge.put(key, current);
            domains.computeIfAbsent(key.domain(), ignored -> new ArrayList<>()).add(current);
        }
        return current;
    }

    private void validate(KnowledgeOwner owner, KnowledgeKey<?> key, @Nullable Object value) {
        if (value != null) {
            Preconditions.checkState(key.type().isInstance(value),
                    "Value %s doesn't match %s for %s.",
                    value, key.type().getName(), key);
        }

        Entry entry = knowledge.get(key);
        if (entry != null && entry.claims != 0 && !Objects.equals(entry.value, value)) {
            violationPolicy.onViolation(new KnowledgeViolation(
                    ViolationKind.COMMIT_CONFLICT,
                    key,
                    value == null ? KnowledgeValue.unknown() : KnowledgeValue.known(value),
                    owner));
        }
    }

    private void commit(KnowledgeOwner owner, KnowledgeCheckpoint checkpoint) {
        var unknown = checkpoint.unknownDomains();
        if (!unknown.isEmpty()) {
            for (String domain : unknown) {
                var entries = domains.getOrDefault(domain, List.of());
                for (Entry candidate : entries) {
                    if (candidate.claims != 0) {
                        validate(owner, candidate.key, null);
                    }
                }
            }
        }
        for (int i = 0; i < checkpoint.size(); i++) {
            validate(owner, checkpoint.key(i), checkpoint.value(i));
        }

        if (!unknown.isEmpty()) {
            for (String domain : unknown) {
                var entries = domains.getOrDefault(domain, List.of());
                for (Entry entry : entries) {
                    entry.value = null;
                }
            }
        }
        for (int i = 0; i < checkpoint.size(); i++) {
            entry(checkpoint.key(i)).value = checkpoint.value(i);
        }
    }

    private <T> void require(KnowledgeOwner requester, KnowledgeKey<T> key, Predicate<? super T> predicate) {
        Entry entry = knowledge.get(key);
        if (entry == null || entry.value == null) {
            violationPolicy.onViolation(new KnowledgeViolation(
                    ViolationKind.REQUIRE_UNKNOWN,
                    key,
                    KnowledgeValue.unknown(),
                    requester));
        } else if (!predicate.test(key.type().cast(entry.value))) {
            violationPolicy.onViolation(new KnowledgeViolation(
                    ViolationKind.REQUIRE_MISMATCH,
                    key,
                    KnowledgeValue.known(entry.value),
                    requester));
        }
    }

    private <T> void reportMutation(KnowledgeOwner reporter, KnowledgeKey<T> key) {
        Entry entry = knowledge.get(key);
        if (entry != null && entry.value != null) {
            violationPolicy.onViolation(new KnowledgeViolation(
                    ViolationKind.FROZEN_MUTATION,
                    key,
                    KnowledgeValue.known(entry.value),
                    reporter));
        }
    }

    private <T> ClaimedScopeHandle claim(KnowledgeKey<T> key) {
        entry(key).claims++;
        return new ClaimedScopeHandleImpl<>(this, key);
    }

    private ClaimedScopeHandle claim(List<KnowledgeKey<?>> keys) {
        for (KnowledgeKey<?> key : keys) {
            entry(key).claims++;
        }
        return new ClaimedMultiScopeHandleImpl(this, keys);
    }

    void release(@NonNull KnowledgeKey<?> key) {
        Entry entry = knowledge.get(Preconditions.checkNotNull(key));
        Preconditions.checkState(entry != null && entry.claims > 0, "Key %s is not claimed.", key);

        entry.claims--;
    }

    private static final class Access implements KnowledgeRuntime {

        private final KnowledgeSupervisor supervisor;
        private final KnowledgeOwner owner;

        private Access(@NonNull KnowledgeSupervisor supervisor, @NonNull KnowledgeOwner owner) {
            Preconditions.checkNotNull(supervisor);
            Preconditions.checkNotNull(owner);

            this.supervisor = supervisor;
            this.owner = owner;
        }

        @Override
        public void commit(@NonNull Consumer<KnowledgeCheckpoint> checkpoint) {
            var changes = new KnowledgeCheckpoint();
            Preconditions.checkNotNull(checkpoint).accept(changes);

            supervisor.commit(owner, changes);
        }

        @Override
        public void commit(@NonNull KnowledgeCheckpoint checkpoint) {
            Preconditions.checkNotNull(checkpoint);

            supervisor.commit(owner, checkpoint);
        }

        @Override
        public <T> boolean matches(@NonNull KnowledgeKey<T> key, @NonNull T expected) {
            Entry entry = supervisor.knowledge.get(Preconditions.checkNotNull(key));
            Preconditions.checkNotNull(expected);

            return entry != null && expected.equals(entry.value);
        }

        @Override
        public <T> void require(@NonNull KnowledgeKey<T> key, @NonNull T expected) {
            Preconditions.checkNotNull(key);
            Preconditions.checkNotNull(expected);

            supervisor.require(owner, key, value -> Objects.equals(value, expected));
        }

        @Override
        public <T> void require(@NonNull KnowledgeKey<T> key, @NonNull Predicate<? super T> predicate) {
            Preconditions.checkNotNull(key);
            Preconditions.checkNotNull(predicate);

            supervisor.require(owner, key, predicate);
        }

        @Override
        public void requireKnown(@NonNull KnowledgeKey<?> key) {
            Preconditions.checkNotNull(key);

            supervisor.require(owner, key, value -> true);
        }

        @Override
        public <T> void reportMutation(@NonNull KnowledgeKey<T> key) {
            Preconditions.checkNotNull(key);

            supervisor.reportMutation(owner, key);
        }

        @NonNull
        @Override
        public <T> ClaimedScopeHandle claim(@NonNull KnowledgeKey<T> key) {
            Preconditions.checkNotNull(key);

            return supervisor.claim(key);
        }

        @NonNull
        @Override
        public ClaimedScopeHandle claim(@NonNull KnowledgeKey<?> @NonNull ... keys) {
            Preconditions.checkNotNull(keys);

            return supervisor.claim(List.of(keys));
        }

        @NonNull
        @Override
        public ClaimedScopeHandle claim(@NonNull List<? extends @NonNull KnowledgeKey<?>> keys) {
            Preconditions.checkNotNull(keys);

            return supervisor.claim(List.copyOf(keys));
        }

        @NonNull
        @Override
        public KnowledgeOwner owner() {
            return owner;
        }
    }
}
