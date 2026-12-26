package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArrayType;

/**
 * Each access uses the group's current buffer and row count, including after a resize.
 */
final class HeapByteBufferColumn extends HeapColumn {

    private final HeapByteBufferPackedPool pool;
    private final int offset;

    HeapByteBufferColumn(PackedLayout.Field field, HeapByteBufferPackedPool pool) {
        super(field.column().type().arrayType);
        this.pool = pool;
        offset = field.offset();
    }

    private int address(int index, PrimitiveArrayType expected) {
        checkType(expected);

        return pool.rowOffset(index) + offset;
    }

    @Override
    public byte getByte(int index) {
        return pool.buffer().get(address(index, PrimitiveArrayType.BYTE));
    }

    @Override
    public void setByte(int index, byte value) {
        pool.buffer().put(address(index, PrimitiveArrayType.BYTE), value);
    }

    @Override
    public short getShort(int index) {
        return pool.buffer().getShort(address(index, PrimitiveArrayType.SHORT));
    }

    @Override
    public void setShort(int index, short value) {
        pool.buffer().putShort(address(index, PrimitiveArrayType.SHORT), value);
    }

    @Override
    public int getInt(int index) {
        return pool.buffer().getInt(address(index, PrimitiveArrayType.INT));
    }

    @Override
    public void setInt(int index, int value) {
        pool.buffer().putInt(address(index, PrimitiveArrayType.INT), value);
    }

    @Override
    public long getLong(int index) {
        return pool.buffer().getLong(address(index, PrimitiveArrayType.LONG));
    }

    @Override
    public void setLong(int index, long value) {
        pool.buffer().putLong(address(index, PrimitiveArrayType.LONG), value);
    }

    @Override
    public float getFloat(int index) {
        return pool.buffer().getFloat(address(index, PrimitiveArrayType.FLOAT));
    }

    @Override
    public void setFloat(int index, float value) {
        pool.buffer().putFloat(address(index, PrimitiveArrayType.FLOAT), value);
    }

    @Override
    public double getDouble(int index) {
        return pool.buffer().getDouble(address(index, PrimitiveArrayType.DOUBLE));
    }

    @Override
    public void setDouble(int index, double value) {
        pool.buffer().putDouble(address(index, PrimitiveArrayType.DOUBLE), value);
    }

    @Override
    public boolean getBool(int index) {
        return pool.buffer().get(address(index, PrimitiveArrayType.BOOL)) != 0;
    }

    @Override
    public void setBool(int index, boolean value) {
        pool.buffer().put(address(index, PrimitiveArrayType.BOOL), (byte) (value ? 1 : 0));
    }

    @Override
    public int length() {
        return pool.length();
    }
}
