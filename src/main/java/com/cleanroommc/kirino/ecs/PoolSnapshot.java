package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;

final class PoolSnapshot {

    private PoolSnapshot() {
    }

    static String format(String poolName, ColumnBinding[] bindings, int capacity) {
        StringBuilder output = new StringBuilder();
        output.append("\n=====").append(poolName).append(" Snapshot=====\n");
        int rows = Math.min(capacity, 10);
        for (ColumnBinding binding : bindings) {
            output.append("Component: ").append(binding.layout.name()).append('\n');
            for (SchemaLayout.Column column : binding.layout.columns().elements()) {
                output.append(String.join(".", column.path())).append(": [");
                appendValues(output, binding.column(column), rows);
                output.append("]\n");
            }
        }

        return output.toString();
    }

    private static void appendValues(StringBuilder output, PrimitiveArray column, int rows) {
        for (int row = 0; row < rows; row++) {
            if (row != 0) {
                output.append(", ");
            }

            switch (column.type()) {
                case BYTE -> output.append(column.getByte(row));
                case SHORT -> output.append(column.getShort(row));
                case INT -> output.append(column.getInt(row));
                case LONG -> output.append(column.getLong(row));
                case FLOAT -> output.append(column.getFloat(row));
                case DOUBLE -> output.append(column.getDouble(row));
                case BOOL -> output.append(column.getBool(row));
            }
        }
    }
}
