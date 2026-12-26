package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.*;

class LegacyStructRegistry {

    private final Map<Class<?>, Data> structDataByClass = new Reference2ObjectOpenHashMap<>();

    private final Map<String, Data> structData = new Object2ObjectOpenHashMap<>();

    private boolean lockRegistry = false;

    void registerStructType(
            String name,
            Class<?> clazz,
            MemberLayout memberLayout,
            StructDef structDef) {

        Preconditions.checkState(!lockRegistry, "The registry is already locked.");
        Preconditions.checkNotNull(name);
        Preconditions.checkState(!structData.containsKey(name),
                "Struct \"%s\" is already registered.", name);
        Preconditions.checkNotNull(clazz);
        Preconditions.checkNotNull(memberLayout);
        Preconditions.checkNotNull(structDef);
        Preconditions.checkArgument(!structDataByClass.containsKey(clazz),
                "Struct class \"%s\" is already registered.", clazz.getName());

        final Data registryData = new Data(name, clazz, structDef, memberLayout, -1);

        structData.put(name, registryData);
        structDataByClass.put(clazz, registryData);
    }

    void lock() {
        Preconditions.checkState(!lockRegistry, "The registry is already locked.");

        lockRegistry = true;
    }

    ImmutableMap<String, Data> getStructDataMap() {
        return ImmutableMap.copyOf(structData);
    }

    boolean structTypeExists(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        return structDataByClass.containsKey(clazz);
    }

    boolean structTypeExists(String name) {
        Preconditions.checkNotNull(name);

        return structData.containsKey(name);
    }

    @Nullable
    MemberLayout getClassMemberLayout(String name) {
        Preconditions.checkNotNull(name);

        Data data = structData.get(name);
        if (data == null) {
            return null;
        }

        return data.memberLayout;
    }

    @Nullable
    String getStructTypeName(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        Data data = structDataByClass.get(clazz);
        return data == null ? null : data.name;
    }

    @Nullable
    Class<?> getStructClass(String name) {
        Preconditions.checkNotNull(name);

        Data data = structData.get(name);
        return data == null ? null : data.structClass;
    }

    @Nullable
    StructDef getStructDef(String name) {
        Preconditions.checkNotNull(name);

        Data data = structData.get(name);
        if (data == null) {
            return null;
        }

        return data.structDef;
    }

    int flattenedUnitCount(String name) {
        Preconditions.checkNotNull(name);

        final Data registryData = structData.get(name);
        Preconditions.checkArgument(registryData != null,
                "Struct type \"%s\" doesn't exist.", name);

        return flattenedUnitCount(registryData);
    }

    private int flattenedUnitCount(Data registryData) {
        int fetched = registryData.unit;
        if (fetched != -1) {
            return fetched;
        }

        int unitCount = 0;
        for (FieldDef fieldDef : registryData.structDef.fields) {
            switch (fieldDef.fieldKind) {
                case STRUCT -> {
                    unitCount += flattenedUnitCount(fieldDef.requireStructTypeName());
                }
                case SCALAR -> {
                    unitCount += FlattenedScalarType.flattenedUnitCount(fieldDef.requireScalarType());
                }
            }
        }

        registryData.unit = unitCount;
        return unitCount;
    }

    private static String formatFieldAccessChain(String... fieldAccessChain) {
        return fieldAccessChain.length == 0 ? "\"\"" : "\"." + String.join(".", fieldAccessChain) + "\"";
    }

    int getFieldOrdinal(String name, String... fieldAccessChain) {
        Preconditions.checkNotNull(name);
        Preconditions.checkNotNull(fieldAccessChain);

        for (String field : fieldAccessChain) {
            Preconditions.checkNotNull(field);
        }

        Data registryData = structData.get(name);
        Preconditions.checkArgument(registryData != null,
                "Struct type \"%s\" doesn't exist.", name);

        if (fieldAccessChain.length == 0) {
            throw new IllegalArgumentException(String.format(
                    "The given \"fieldAccessChain\"=%s must not be empty.", formatFieldAccessChain(fieldAccessChain)));
        }

        String accessChain = fieldAccessChain[0];

        MemberLayout memberLayout = registryData.memberLayout;
        int index = 0;
        boolean match = false;
        while (!match && index < memberLayout.fieldNames.size()) {
            if (memberLayout.fieldNames.get(index).equals(accessChain)) {
                match = true;
            } else {
                index++;
            }
        }

        if (!match) {
            throw new IllegalArgumentException(String.format(
                    "Can't find a field (from component \"%s\") that matches the \"fieldAccessChain\"=%s.",
                    name, formatFieldAccessChain(fieldAccessChain)));
        }

        StructDef structDef = registryData.structDef;
        List<FieldDef> fields = structDef.fields;

        int ordinal = 0;
        for (int i = 0; i < index; i++) {
            FieldDef fieldDef = fields.get(i);

            if (fieldDef.fieldKind == FieldKind.SCALAR) {
                ordinal += FlattenedScalarType.flattenedUnitCount(fieldDef.requireScalarType());
            } else {
                ordinal += flattenedUnitCount(fieldDef.requireStructTypeName());
            }
        }

        FieldDef fieldDef = structDef.fields.get(index);
        if (fieldDef.fieldKind == FieldKind.SCALAR) {
            ScalarType scalar = fieldDef.requireScalarType();
            if (scalar.isSingular()) {

                if (fieldAccessChain.length != 1) {
                    throw new IllegalArgumentException(String.format(
                            "The given \"fieldAccessChain\"=%s provides redundant terms after the deepest field (for component \"%s\").",
                            formatFieldAccessChain(fieldAccessChain), name));
                }

                return ordinal;
            } else {
                if (fieldAccessChain.length == 1) {
                    throw new IllegalArgumentException(String.format(
                            "The given \"fieldAccessChain\"=%s can't reach the deepest field (for component \"%s\").",
                            formatFieldAccessChain(fieldAccessChain), name));
                }

                if (fieldAccessChain.length != 2) {
                    throw new IllegalArgumentException(String.format(
                            "The given \"fieldAccessChain\"=%s provides redundant terms after the deepest field (for component \"%s\").",
                            formatFieldAccessChain(fieldAccessChain),
                            name));
                }

                String accessChain2 = fieldAccessChain[1];
                int ordinalOffset = scalar.ordinalOffsetOfField(accessChain2);
                if (ordinalOffset != -1) {
                    return ordinal + ordinalOffset;
                }

                StringBuilder errorMsg = new StringBuilder();
                errorMsg.append(String.format("The given \"fieldAccessChain\"=%s is invalid (for component \"%s\").",
                        formatFieldAccessChain(fieldAccessChain),
                        name));
                errorMsg.append(String.format(" Failed to query the ordinal offset of \"%s\" in the scalar type \"%s\".",
                        fieldAccessChain[1],
                        scalar));
                String[] fieldNames = Preconditions.checkNotNull(scalar.fieldNames);
                if (Arrays.stream(fieldNames).noneMatch(str -> str.equals(accessChain2))) {
                    errorMsg.append(String.format(" The scalar type \"%s\" doesn't contain field \"%s\".",
                            scalar,
                            fieldAccessChain[1]));
                }

                throw new IllegalArgumentException(errorMsg.toString());
            }
        } else {
            if (fieldAccessChain.length == 1) {
                throw new IllegalArgumentException(String.format(
                        "The given \"fieldAccessChain\"=%s can't reach the deepest field (for component \"%s\").",
                        formatFieldAccessChain(fieldAccessChain),
                        name));
            }

            String[] newFieldAccessChain = new String[fieldAccessChain.length - 1];
            System.arraycopy(fieldAccessChain, 1, newFieldAccessChain, 0, newFieldAccessChain.length);
            return ordinal + getFieldOrdinal(structDef.fields.get(index).requireStructTypeName(), newFieldAccessChain);
        }
    }

    private final LegacyAccessHandlePool structLegacyAccessHandlePool = new LegacyAccessHandlePool();

    @Nullable
    Object newStruct(String name, Object... args) {
        Preconditions.checkNotNull(name);
        Preconditions.checkNotNull(args);

        for (Object arg : args) {
            Preconditions.checkNotNull(arg);
        }

        Data registryData = structData.get(name);
        if (registryData == null) {
            return null;
        }

        StructDef structDef = registryData.structDef;
        Class<?> structClass = registryData.structClass;
        MemberLayout memberLayout = registryData.memberLayout;

        if (!structLegacyAccessHandlePool.classRegistered(structClass)) {
            structLegacyAccessHandlePool.register(structClass, memberLayout);
        }

        Object output = Preconditions.checkNotNull(structLegacyAccessHandlePool.newClass(structClass));

        int index = 0;
        for (int i = 0; i < structDef.fields.size(); i++) {
            FieldDef fieldDef = structDef.fields.get(i);
            String fieldName = memberLayout.fieldNames.get(i);

            Object value = null;
            int unitCount = 0;

            switch (fieldDef.fieldKind) {
                case SCALAR -> {
                    ScalarType scalar = fieldDef.requireScalarType();
                    unitCount = FlattenedScalarType.flattenedUnitCount(scalar);
                    value = scalar.newScalar(Arrays.copyOfRange(args, index, index + unitCount));
                }
                case STRUCT -> {
                    String nested = fieldDef.requireStructTypeName();
                    unitCount = flattenedUnitCount(nested);
                    value = newStruct(nested, Arrays.copyOfRange(args, index, index + unitCount));
                }
            }

            index += unitCount;

            structLegacyAccessHandlePool.setFieldValue(structClass, output, fieldName, value);
        }

        return output;
    }

    Object[] flattenStruct(Object structInstance) {
        Preconditions.checkNotNull(structInstance);

        Class<?> structClass = structInstance.getClass();
        Data registryData = structDataByClass.get(structClass);
        if (registryData == null) {
            throw new IllegalArgumentException("Struct class " + structInstance.getClass().getName() + " isn't registered.");
        }

        StructDef structDef = registryData.structDef;
        MemberLayout memberLayout = registryData.memberLayout;

        if (!structLegacyAccessHandlePool.classRegistered(structClass)) {
            structLegacyAccessHandlePool.register(structClass, memberLayout);
        }

        Object[] args = new Object[flattenedUnitCount(registryData)];

        int index = 0;
        for (int i = 0; i < structDef.fields.size(); i++) {
            FieldDef fieldDef = structDef.fields.get(i);
            String fieldName = memberLayout.fieldNames.get(i);

            int unitCount;
            Object[] values = switch (fieldDef.fieldKind) {
                case SCALAR -> {
                    ScalarType scalar = fieldDef.requireScalarType();
                    unitCount = FlattenedScalarType.flattenedUnitCount(scalar);
                    Object field = structLegacyAccessHandlePool.getFieldValue(structClass, structInstance, fieldName);
                    yield scalar.flattenScalar(Preconditions.checkNotNull(field));
                }
                case STRUCT -> {
                    unitCount = flattenedUnitCount(fieldDef.requireStructTypeName());
                    Object field = structLegacyAccessHandlePool.getFieldValue(structClass, structInstance, fieldName);
                    yield flattenStruct(Preconditions.checkNotNull(field));
                }
            };

            System.arraycopy(values, 0, args, index, unitCount);
            index += unitCount;
        }

        return args;
    }

    static class Data {

        private final String name;
        private final Class<?> structClass;
        private final StructDef structDef;
        private final MemberLayout memberLayout;
        private int unit;

        private Data(String name, Class<?> structClass, StructDef structDef, MemberLayout memberLayout, int unit) {
            this.name = name;
            this.structClass = structClass;
            this.structDef = structDef;
            this.memberLayout = memberLayout;
            this.unit = unit;
        }

        String getName() {
            return name;
        }

        Class<?> getStructClass() {
            return structClass;
        }

        int getUnit() {
            return unit;
        }

        MemberLayout getMemberLayout() {
            return memberLayout;
        }

        StructDef getStructDef() {
            return structDef;
        }

        @Override
        public int hashCode() {
            int hash = 31 * structDef.hashCode();
            hash = 31 * hash + memberLayout.hashCode();
            hash = 31 * hash + unit;
            return hash;
        }

        final Data copy() {
            return new Data(name, structClass, structDef, memberLayout, unit);
        }
    }
}
