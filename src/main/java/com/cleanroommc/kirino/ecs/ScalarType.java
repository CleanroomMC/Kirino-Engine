package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.schemata.collections.ObjectArrayView;
import com.google.common.base.Preconditions;
import org.joml.*;
import org.jspecify.annotations.Nullable;

import java.util.*;

enum ScalarType {
    BYTE(FlattenedScalarType.BYTE),
    SHORT(FlattenedScalarType.SHORT),
    INT(FlattenedScalarType.INT),
    LONG(FlattenedScalarType.LONG),
    FLOAT(FlattenedScalarType.FLOAT),
    DOUBLE(FlattenedScalarType.DOUBLE),
    BOOL(FlattenedScalarType.BOOL),
    VEC2(Vector2f.class, FlattenedScalarType.FLOAT, "x", "y"),
    VEC3(Vector3f.class, FlattenedScalarType.FLOAT, "x", "y", "z"),
    VEC4(Vector4f.class, FlattenedScalarType.FLOAT, "x", "y", "z", "w"),
    MAT3(Matrix3f.class, FlattenedScalarType.FLOAT, "m00", "m01", "m02", "m10", "m11", "m12", "m20", "m21", "m22"),
    MAT4(Matrix4f.class, FlattenedScalarType.FLOAT,
            "m00", "m01", "m02", "m03", "m10", "m11", "m12", "m13",
            "m20", "m21", "m22", "m23", "m30", "m31", "m32", "m33"),
    IVEC2(Vector2i.class, FlattenedScalarType.INT, "x", "y"),
    IVEC3(Vector3i.class, FlattenedScalarType.INT, "x", "y", "z"),
    IVEC4(Vector4i.class, FlattenedScalarType.INT, "x", "y", "z", "w");

    final Class<?> clazz;
    final String @Nullable [] fieldNames;
    final FlattenedScalarType primitiveType;
    final int unitCount;
    final ObjectArrayView<FlattenedScalarType> flattenedTypes;
    final Class<?> boxedClass;
    private final String[] sortedNames;
    private final int[] ordinals;

    ScalarType(FlattenedScalarType primitiveType) {
        this(primitiveType.clazz, primitiveType);
    }

    ScalarType(Class<?> clazz, FlattenedScalarType primitiveType, String... fields) {
        this.clazz = clazz;
        boxedClass = clazz.isPrimitive() ? primitiveType.boxedClass : clazz;
        this.primitiveType = primitiveType;
        unitCount = fields.length == 0 ? 1 : fields.length;
        FlattenedScalarType[] types = new FlattenedScalarType[unitCount];
        Arrays.fill(types, primitiveType);
        flattenedTypes = ObjectArrayView.copyOf(types);
        sortedNames = fields.clone();
        Arrays.sort(sortedNames);
        ordinals = new int[fields.length];
        for (int i = 0; i < fields.length; i++) {
            ordinals[Arrays.binarySearch(sortedNames, fields[i])] = i;
        }

        fieldNames = fields.length == 0 ? null : sortedNames.clone();
    }

    boolean isSingular() {
        return ordinals.length == 0;
    }

    int ordinalOffsetOfField(String field) {
        Preconditions.checkNotNull(field);

        int index = Arrays.binarySearch(sortedNames, field);
        return index < 0 ? -1 : ordinals[index];
    }

    @Nullable
    Object newScalar(Object... args) {
        Preconditions.checkNotNull(args);

        if (args.length != unitCount) {
            return null;
        }

        for (Object arg : args) {
            if (!primitiveType.boxedClass.isInstance(arg)) {
                return null;
            }
        }

        return ScalarCodec.create(this, new ArrayValues(args), 0, 0);
    }

    Object[] flattenScalar(Object instance) {
        Preconditions.checkNotNull(instance);
        Preconditions.checkArgument(boxedClass.isInstance(instance), "Expected type \"%s\", got %s.", boxedClass, instance.getClass());

        Object[] result = new Object[unitCount];
        ScalarCodec.write(this, instance, new ArrayValues(result), 0, 0);
        return result;
    }
}
