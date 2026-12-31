package com.cleanroommc.kirino.engine.semantic;

import com.cleanroommc.anone.value.CanIgnoreReturnValue;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

public final class KnowledgeCheckpoint {

    private KnowledgeKey<?>[] keys = new KnowledgeKey<?>[4];
    private Object[] values = new Object[4];
    private int size;
    private Set<String> unknownDomains;

    @CanIgnoreReturnValue
    @NonNull
    public <T> KnowledgeCheckpoint know(@NonNull KnowledgeKey<T> key, @NonNull T value) {
        return set(Preconditions.checkNotNull(key), Preconditions.checkNotNull(value));
    }

    @CanIgnoreReturnValue
    @NonNull
    public KnowledgeCheckpoint unknown(@NonNull KnowledgeKey<?> key) {
        return set(Preconditions.checkNotNull(key), null);
    }

    private KnowledgeCheckpoint set(KnowledgeKey<?> key, @Nullable Object value) {
        for (int i = 0; i < size; i++) {
            if (key.equals(keys[i])) {
                values[i] = value;
                return this;
            }
        }

        if (size == keys.length) {
            keys = Arrays.copyOf(keys, size * 2);
            values = Arrays.copyOf(values, size * 2);
        }
        keys[size] = key;
        values[size++] = value;
        return this;
    }

    @CanIgnoreReturnValue
    @NonNull
    public KnowledgeCheckpoint unknownDomain(@NonNull String domain) {
        Preconditions.checkNotNull(domain);

        if (unknownDomains == null) {
            unknownDomains = new LinkedHashSet<>();
        }
        unknownDomains.add(domain);
        return this;
    }

    @NonNull
    public KnowledgeKey<?> @NonNull [] keys() {
        return Arrays.copyOf(keys, size);
    }

    int size() {
        return size;
    }

    KnowledgeKey<?> key(int index) {
        return keys[index];
    }

    @Nullable
    Object value(int index) {
        return values[index];
    }

    Set<String> unknownDomains() {
        return unknownDomains == null ? Set.of() : unknownDomains;
    }
}
