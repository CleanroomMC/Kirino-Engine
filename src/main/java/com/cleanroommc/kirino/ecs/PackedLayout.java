package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.schemata.collections.ObjectArrayView;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.List;

/**
 * Each group stores fields in schema order without padding, with offsets and stride
 * measured in bytes and logical ordinals preserved across storage layouts.
 */
record PackedLayout(int group, int stride, ObjectArrayView<Field> fields) {

    static final int UNPACKED = -1;
    private static final ObjectArrayView<PackedLayout> EMPTY = ObjectArrayView.copyOf(new PackedLayout[0]);

    record Field(SchemaLayout.Column column, int offset) {
    }

    static ObjectArrayView<PackedLayout> compile(List<SchemaLayout.Column> columns) {
        Int2ObjectLinkedOpenHashMap<Builder> groups = null;
        for (SchemaLayout.Column column : columns) {
            if (column.packedGroup() != UNPACKED) {
                if (groups == null) {
                    groups = new Int2ObjectLinkedOpenHashMap<>();
                }

                groups.computeIfAbsent(column.packedGroup(), Builder::new).add(column);
            }
        }

        if (groups == null) {
            return EMPTY;
        }

        List<PackedLayout> layouts = new ObjectArrayList<>(groups.size());
        for (Builder group : groups.values()) {
            layouts.add(group.build());
        }

        return ObjectArrayView.copyOf(layouts, PackedLayout[]::new);
    }

    private static final class Builder {

        private final int group;
        private final List<Field> fields = new ObjectArrayList<>();
        private int stride;

        private Builder(int group) {
            this.group = group;
        }

        private void add(SchemaLayout.Column column) {
            fields.add(new Field(column, stride));
            stride = Math.addExact(stride, column.type().bytes);
        }

        private PackedLayout build() {
            return new PackedLayout(group, stride, ObjectArrayView.copyOf(fields, Field[]::new));
        }
    }
}
