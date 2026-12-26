package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArrayType;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * Each column owns one primitive array and retains its identity across resizes.
 */
final class HeapArrayColumn extends HeapColumn implements RowStorage {

    private int length;
    private byte @Nullable [] byteArray;
    private short @Nullable [] shortArray;
    private int @Nullable [] intArray;
    private long @Nullable [] longArray;
    private float @Nullable [] floatArray;
    private double @Nullable [] doubleArray;
    private boolean @Nullable [] booleanArray;

    HeapArrayColumn(byte[] array) {
        super(PrimitiveArrayType.BYTE);
        length = array.length;
        byteArray = array;
    }

    HeapArrayColumn(short[] array) {
        super(PrimitiveArrayType.SHORT);
        length = array.length;
        shortArray = array;
    }

    HeapArrayColumn(int[] array) {
        super(PrimitiveArrayType.INT);
        length = array.length;
        intArray = array;
    }

    HeapArrayColumn(long[] array) {
        super(PrimitiveArrayType.LONG);
        length = array.length;
        longArray = array;
    }

    HeapArrayColumn(float[] array) {
        super(PrimitiveArrayType.FLOAT);
        length = array.length;
        floatArray = array;
    }

    HeapArrayColumn(double[] array) {
        super(PrimitiveArrayType.DOUBLE);
        length = array.length;
        doubleArray = array;
    }

    HeapArrayColumn(boolean[] array) {
        super(PrimitiveArrayType.BOOL);
        length = array.length;
        booleanArray = array;
    }

    HeapArrayColumn(SchemaLayout.Column column, int length) {
        super(column.type().arrayType);
        this.length = length;
        switch (type()) {
            case BYTE -> byteArray = new byte[length];
            case SHORT -> shortArray = new short[length];
            case INT -> intArray = new int[length];
            case LONG -> longArray = new long[length];
            case FLOAT -> floatArray = new float[length];
            case DOUBLE -> doubleArray = new double[length];
            case BOOL -> booleanArray = new boolean[length];
        }
    }

    @Override
    public void copyTo(int sourceRow, RowStorage destination, int targetRow) {
        HeapArrayColumn target = (HeapArrayColumn) destination;
        switch (type()) {
            case BYTE -> checkNotNull(target.byteArray)[targetRow] = checkNotNull(byteArray)[sourceRow];
            case SHORT -> checkNotNull(target.shortArray)[targetRow] = checkNotNull(shortArray)[sourceRow];
            case INT -> checkNotNull(target.intArray)[targetRow] = checkNotNull(intArray)[sourceRow];
            case LONG -> checkNotNull(target.longArray)[targetRow] = checkNotNull(longArray)[sourceRow];
            case FLOAT -> checkNotNull(target.floatArray)[targetRow] = checkNotNull(floatArray)[sourceRow];
            case DOUBLE -> checkNotNull(target.doubleArray)[targetRow] = checkNotNull(doubleArray)[sourceRow];
            case BOOL -> checkNotNull(target.booleanArray)[targetRow] = checkNotNull(booleanArray)[sourceRow];
        }
    }

    @Override
    public Object detachStorage() {
        Object allocation = switch (type()) {
            case BYTE -> byteArray;
            case SHORT -> shortArray;
            case INT -> intArray;
            case LONG -> longArray;
            case FLOAT -> floatArray;
            case DOUBLE -> doubleArray;
            case BOOL -> booleanArray;
        };
        replaceStorage(resizedStorage(0), 0);
        return checkNotNull(allocation);
    }

    @Override
    public Object resizedStorage(int newLength) {
        return switch (type()) {
            case BYTE -> Arrays.copyOf(checkNotNull(byteArray), newLength);
            case SHORT -> Arrays.copyOf(checkNotNull(shortArray), newLength);
            case INT -> Arrays.copyOf(checkNotNull(intArray), newLength);
            case LONG -> Arrays.copyOf(checkNotNull(longArray), newLength);
            case FLOAT -> Arrays.copyOf(checkNotNull(floatArray), newLength);
            case DOUBLE -> Arrays.copyOf(checkNotNull(doubleArray), newLength);
            case BOOL -> Arrays.copyOf(checkNotNull(booleanArray), newLength);
        };
    }

    @Override
    public void replaceStorage(Object replacement, int newLength) {
        switch (type()) {
            case BYTE -> byteArray = (byte[]) replacement;
            case SHORT -> shortArray = (short[]) replacement;
            case INT -> intArray = (int[]) replacement;
            case LONG -> longArray = (long[]) replacement;
            case FLOAT -> floatArray = (float[]) replacement;
            case DOUBLE -> doubleArray = (double[]) replacement;
            case BOOL -> booleanArray = (boolean[]) replacement;
        }

        length = newLength;
    }

    @Override
    public byte getByte(int index) {
        checkType(PrimitiveArrayType.BYTE);

        return checkNotNull(byteArray)[index];
    }

    @Override
    public void setByte(int index, byte value) {
        checkType(PrimitiveArrayType.BYTE);

        checkNotNull(byteArray)[index] = value;
    }

    @Override
    public short getShort(int index) {
        checkType(PrimitiveArrayType.SHORT);

        return checkNotNull(shortArray)[index];
    }

    @Override
    public void setShort(int index, short value) {
        checkType(PrimitiveArrayType.SHORT);

        checkNotNull(shortArray)[index] = value;
    }

    @Override
    public int getInt(int index) {
        checkType(PrimitiveArrayType.INT);

        return checkNotNull(intArray)[index];
    }

    @Override
    public void setInt(int index, int value) {
        checkType(PrimitiveArrayType.INT);

        checkNotNull(intArray)[index] = value;
    }

    @Override
    public long getLong(int index) {
        checkType(PrimitiveArrayType.LONG);

        return checkNotNull(longArray)[index];
    }

    @Override
    public void setLong(int index, long value) {
        checkType(PrimitiveArrayType.LONG);

        checkNotNull(longArray)[index] = value;
    }

    @Override
    public float getFloat(int index) {
        checkType(PrimitiveArrayType.FLOAT);

        return checkNotNull(floatArray)[index];
    }

    @Override
    public void setFloat(int index, float value) {
        checkType(PrimitiveArrayType.FLOAT);

        checkNotNull(floatArray)[index] = value;
    }

    @Override
    public double getDouble(int index) {
        checkType(PrimitiveArrayType.DOUBLE);

        return checkNotNull(doubleArray)[index];
    }

    @Override
    public void setDouble(int index, double value) {
        checkType(PrimitiveArrayType.DOUBLE);

        checkNotNull(doubleArray)[index] = value;
    }

    @Override
    public boolean getBool(int index) {
        checkType(PrimitiveArrayType.BOOL);

        return checkNotNull(booleanArray)[index];
    }

    @Override
    public void setBool(int index, boolean value) {
        checkType(PrimitiveArrayType.BOOL);

        checkNotNull(booleanArray)[index] = value;
    }

    @Override
    public int length() {
        return length;
    }
}
