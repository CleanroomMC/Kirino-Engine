package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.GeneratedInvocation;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

final class ArrayValues implements PrimitiveValues {

    private final @Nullable Object[] values;

    ArrayValues(@Nullable Object[] values) {
        this.values = Preconditions.checkNotNull(values);
    }

    @Override
    @GeneratedInvocation
    public byte getByte(int column, int row) {
        return (byte) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setByte(int column, int row, byte value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public short getShort(int column, int row) {
        return (short) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setShort(int column, int row, short value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public int getInt(int column, int row) {
        return (int) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setInt(int column, int row, int value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public long getLong(int column, int row) {
        return (long) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setLong(int column, int row, long value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public float getFloat(int column, int row) {
        return (float) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setFloat(int column, int row, float value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public double getDouble(int column, int row) {
        return (double) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setDouble(int column, int row, double value) {
        values[column] = value;
    }

    @Override
    @GeneratedInvocation
    public boolean getBool(int column, int row) {
        return (boolean) Preconditions.checkNotNull(values[column]);
    }

    @Override
    @GeneratedInvocation
    public void setBool(int column, int row, boolean value) {
        values[column] = value;
    }
}
