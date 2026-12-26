package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

import java.util.Objects;

/**
 * Each layout owns one stateless codec. Bindings supply live storage on every call.
 */
final class ObjectCodec {

    private static final PackedStorageBackend DEFAULT_PACKED_BACKEND = new HeapByteBufferBackend();

    final SchemaLayout layout;
    final PackedStorageBackend packedBackend;
    final GeneratedCodec generated;

    ObjectCodec(SchemaLayout layout) {
        this(layout, new AccessHandlePool());
    }

    ObjectCodec(SchemaLayout layout, AccessHandlePool handles) {
        this(layout, handles, DEFAULT_PACKED_BACKEND);
    }

    ObjectCodec(SchemaLayout layout, AccessHandlePool handles, PackedStorageBackend packedBackend) {
        this.layout = Preconditions.checkNotNull(layout);
        this.packedBackend = Preconditions.checkNotNull(packedBackend);
        generated = CodecGenerator.generate(layout, handles, packedBackend);
    }

    Object create(Object... values) {
        Preconditions.checkNotNull(values);
        if (values.length != layout.unitCount()) {
            throw new IllegalArgumentException("Expected " + layout.unitCount() + " values for \"" + layout.name()
                    + "\", got " + values.length + ".");
        }

        generated.validateValues(values, layout);
        return generated.create(new ArrayValues(values), 0);
    }

    Object[] flatten(Object instance) {
        Object[] values = new Object[layout.unitCount()];
        flattenInto(instance, values, 0);
        return values;
    }

    void flattenInto(Object instance, @Nullable Object[] values, int offset) {
        Objects.checkFromIndexSize(offset, layout.unitCount(), values.length);
        validate(instance);

        generated.flatten(instance, new ArrayValues(values), offset, 0);
    }

    void validate(Object instance) {
        Preconditions.checkNotNull(instance);
        Preconditions.checkArgument(layout.javaClass().isInstance(instance),
                "Expected type \"%s\".", layout.javaClass());

        generated.validate(instance);
    }

    Object read(PrimitiveValues values, int row) {
        if (values instanceof ColumnBinding binding && binding.codec == this) {
            return generated.read(binding, row);
        }

        return generated.create(values, row);
    }

    void write(Object instance, PrimitiveValues values, int row) {
        validate(instance);
        writeValidated(instance, values, row);
    }

    /**
     * Validated references must remain intact until the last write.
     */
    void writeValidated(Object instance, PrimitiveValues values, int row) {
        if (values instanceof ColumnBinding binding && binding.codec == this) {
            generated.write(instance, binding, row);
        } else {
            generated.flatten(instance, values, 0, row);
        }
    }
}
