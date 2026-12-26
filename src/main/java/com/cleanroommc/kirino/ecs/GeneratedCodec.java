package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.GeneratedInvocation;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

interface GeneratedCodec {

    @GeneratedInvocation
    static void checkReference(@Nullable Object value, String message) {
        Preconditions.checkArgument(value != null, message);
    }

    @GeneratedInvocation
    static void checkValues(Object[] values, SchemaLayout layout, int first, int end, Class<?> type) {
        for (int i = first; i < end; i++) {
            Object value = Preconditions.checkNotNull(values[i]);
            if (value.getClass() != type) {
                String path = String.join(".", layout.columns().get(i).path().elements());
                throw new IllegalArgumentException("Invalid value for " + layout.name() + "." + path + ".");
            }
        }
    }

    @GeneratedInvocation
    static IllegalStateException constructorFailure(Throwable failure, String name) {
        if (failure instanceof Error error) {
            throw error;
        }

        return new IllegalStateException("Cannot construct in " + name + ".", failure);
    }

    void validate(Object instance);

    void validateValues(Object[] values, SchemaLayout layout);

    void write(Object instance, ColumnBinding binding, int row);

    Object read(ColumnBinding binding, int row);

    void flatten(Object instance, PrimitiveValues values, int offset, int row);

    Object create(PrimitiveValues values, int row);
}
