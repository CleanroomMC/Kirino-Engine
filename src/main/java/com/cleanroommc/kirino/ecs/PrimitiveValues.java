package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.GeneratedInvocation;

interface PrimitiveValues {

    @GeneratedInvocation
    byte getByte(int column, int row);

    @GeneratedInvocation
    void setByte(int column, int row, byte value);

    @GeneratedInvocation
    short getShort(int column, int row);

    @GeneratedInvocation
    void setShort(int column, int row, short value);

    @GeneratedInvocation
    int getInt(int column, int row);

    @GeneratedInvocation
    void setInt(int column, int row, int value);

    @GeneratedInvocation
    long getLong(int column, int row);

    @GeneratedInvocation
    void setLong(int column, int row, long value);

    @GeneratedInvocation
    float getFloat(int column, int row);

    @GeneratedInvocation
    void setFloat(int column, int row, float value);

    @GeneratedInvocation
    double getDouble(int column, int row);

    @GeneratedInvocation
    void setDouble(int column, int row, double value);

    @GeneratedInvocation
    boolean getBool(int column, int row);

    @GeneratedInvocation
    void setBool(int column, int row, boolean value);
}
