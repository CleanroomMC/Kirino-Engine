package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.GeneratedInvocation;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.google.common.base.Preconditions;

/**
 * Logical column ordinals are independent of the physical units copied and resized by the pool.
 */
final class ColumnBinding implements PrimitiveValues {

    final SchemaLayout layout;
    final ObjectCodec codec;

    private final PrimitiveArray[] columns;
    final RowStorage[] storage;
    final int componentIndex;

    ColumnBinding(SchemaLayout layout, ObjectCodec codec, int length, int componentIndex) {
        Preconditions.checkArgument(layout == codec.layout, "The binding and codec must share a layout.");

        this.layout = layout;
        this.codec = codec;
        this.componentIndex = componentIndex;

        PackedLayout[] groups = layout.packedLayouts().elements();
        if (groups.length == 0) {
            HeapArrayColumn[] arrayColumns = new HeapArrayColumn[layout.unitCount()];
            for (SchemaLayout.Column column : layout.columns().elements()) {
                arrayColumns[column.ordinal()] = new HeapArrayColumn(column, length);
            }

            columns = arrayColumns;
            storage = arrayColumns;
            return;
        }

        int count = layout.unitCount();
        for (PackedLayout group : groups) {
            count -= group.fields().size() - 1;
        }

        columns = new PrimitiveArray[layout.unitCount()];
        storage = new RowStorage[count];
        int next = 0;
        for (PackedLayout group : groups) {
            PackedDataPool pool = codec.packedBackend.createPool(group, length);
            pool.bindColumns(columns);
            storage[next++] = pool;
        }

        for (SchemaLayout.Column column : layout.columns().elements()) {
            if (column.packedGroup() == PackedLayout.UNPACKED) {
                HeapArrayColumn arrayColumn = new HeapArrayColumn(column, length);
                columns[column.ordinal()] = arrayColumn;
                storage[next++] = arrayColumn;
            }
        }
    }

    /**
     * Resolves a column descriptor against these live columns.
     *
     * @param column Descriptor owned by this binding's exact layout
     * @return The live wrapper for the ordinal
     * @throws IllegalArgumentException If the descriptor does not belong to the layout
     */
    PrimitiveArray column(SchemaLayout.Column column) {
        Preconditions.checkNotNull(column);
        Preconditions.checkArgument(
                column.ordinal() < columns.length
                        && layout.columns().elements()[column.ordinal()] == column,
                "Column doesn't belong to \"%s\".", layout.name());

        return columns[column.ordinal()];
    }

    @Override
    @GeneratedInvocation
    public byte getByte(int column, int row) {
        return columns[column].getByte(row);
    }

    @Override
    @GeneratedInvocation
    public void setByte(int column, int row, byte value) {
        columns[column].setByte(row, value);
    }

    @Override
    @GeneratedInvocation
    public short getShort(int column, int row) {
        return columns[column].getShort(row);
    }

    @Override
    @GeneratedInvocation
    public void setShort(int column, int row, short value) {
        columns[column].setShort(row, value);
    }

    @Override
    @GeneratedInvocation
    public int getInt(int column, int row) {
        return columns[column].getInt(row);
    }

    @Override
    @GeneratedInvocation
    public void setInt(int column, int row, int value) {
        columns[column].setInt(row, value);
    }

    @Override
    @GeneratedInvocation
    public long getLong(int column, int row) {
        return columns[column].getLong(row);
    }

    @Override
    @GeneratedInvocation
    public void setLong(int column, int row, long value) {
        columns[column].setLong(row, value);
    }

    @Override
    @GeneratedInvocation
    public float getFloat(int column, int row) {
        return columns[column].getFloat(row);
    }

    @Override
    @GeneratedInvocation
    public void setFloat(int column, int row, float value) {
        columns[column].setFloat(row, value);
    }

    @Override
    @GeneratedInvocation
    public double getDouble(int column, int row) {
        return columns[column].getDouble(row);
    }

    @Override
    @GeneratedInvocation
    public void setDouble(int column, int row, double value) {
        columns[column].setDouble(row, value);
    }

    @Override
    @GeneratedInvocation
    public boolean getBool(int column, int row) {
        return columns[column].getBool(row);
    }

    @Override
    @GeneratedInvocation
    public void setBool(int column, int row, boolean value) {
        columns[column].setBool(row, value);
    }
}
