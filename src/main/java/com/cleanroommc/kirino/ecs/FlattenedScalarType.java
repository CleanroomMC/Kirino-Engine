package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArrayType;
import com.cleanroommc.kirino.schemata.collections.ObjectArrayView;

import java.lang.invoke.MethodType;

enum FlattenedScalarType {
    BYTE(byte.class, Byte.BYTES, "Byte"),
    SHORT(short.class, Short.BYTES, "Short"),
    INT(int.class, Integer.BYTES, "Int"),
    LONG(long.class, Long.BYTES, "Long"),
    FLOAT(float.class, Float.BYTES, "Float"),
    DOUBLE(double.class, Double.BYTES, "Double"),
    BOOL(boolean.class, Byte.BYTES, "Bool");

    final Class<?> clazz;
    final Class<?> boxedClass;
    final PrimitiveArrayType arrayType;
    final int bytes;
    final String accessorSuffix;

    FlattenedScalarType(Class<?> clazz, int bytes, String accessorSuffix) {
        this.clazz = clazz;
        boxedClass = MethodType.methodType(clazz).wrap().returnType();
        arrayType = PrimitiveArrayType.valueOf(name());
        this.bytes = bytes;
        this.accessorSuffix = accessorSuffix;
    }

    static ObjectArrayView<FlattenedScalarType> flatten(ScalarType type) {
        return type.flattenedTypes;
    }

    static int flattenedUnitCount(ScalarType type) {
        return type.unitCount;
    }
}
