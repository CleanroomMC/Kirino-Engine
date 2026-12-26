package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;
import com.google.common.collect.ImmutableMap;
import it.unimi.dsi.fastutil.objects.*;
import org.jspecify.annotations.Nullable;

import java.util.*;

/**
 * Registers nested value schemas and resolves them before component preparation.
 *
 * <p>Forward references can be registered before their target. Layout preparation
 * rejects cycles, and lock binds codecs before the registry is shared with sessions.</p>
 */
class StructRegistry {

    private final Map<Class<?>, Data> structDataByClass = new Reference2ObjectOpenHashMap<>();

    private final Map<String, Data> structData = new Object2ObjectOpenHashMap<>();

    private boolean lockRegistry = false;

    /**
     * Registers a named struct and its Java member order for later layout resolution.
     *
     * @param name Unique struct registry name
     * @param clazz Exact concrete Java class for the struct
     * @param memberLayout Field names ordered to match the struct definition
     * @param structDef Registered field definitions in member order
     * @throws IllegalStateException If registration is closed or the name is taken
     * @throws IllegalArgumentException If the class is already registered
     * @throws NullPointerException If a required argument is null
     */
    synchronized void registerStructType(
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

    /**
     * Resolves struct layouts and prepares codecs before closing registration.
     *
     * @throws IllegalStateException If the registry is already locked
     * @throws IllegalArgumentException If a definition is invalid, cyclic, or references an unknown struct
     */
    synchronized void lock() {
        Preconditions.checkState(!lockRegistry, "The registry is already locked.");

        Map<Data, ObjectCodec> prepared = new Reference2ObjectOpenHashMap<>();
        AccessHandlePool handles = new AccessHandlePool();
        for (Data data : structData.values()) {
            ObjectCodec codec = data.codec;
            prepared.put(data, codec == null ? new ObjectCodec(getLayout(data.name), handles) : codec);
        }

        prepared.forEach((data, codec) -> {
            data.codec = codec;
            data.unit = codec.layout.unitCount();
        });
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
    //</editor-fold>

    int flattenedUnitCount(String name) {
        Preconditions.checkNotNull(name);

        final Data registryData = structData.get(name);
        Preconditions.checkArgument(registryData != null,
                "Struct type \"%s\" doesn't exist.", name);

        return flattenedUnitCount(registryData);
    }

    private int flattenedUnitCount(Data registryData) {
        int count = registryData.unit;
        if (count == -1) {
            count = getLayout(registryData.name).unitCount();
            registryData.unit = count;
        }

        return count;
    }

    SchemaLayout getLayout(String name) {
        Data data = structData.get(Preconditions.checkNotNull(name));
        Preconditions.checkArgument(data != null, "Struct type \"%s\" doesn't exist.", name);

        SchemaLayout layout = data.layout;
        return layout == null ? prepareLayout(name) : layout;
    }

    private synchronized SchemaLayout prepareLayout(String name) {
        Map<String, SchemaLayout> compiled = new Object2ObjectLinkedOpenHashMap<>();
        SchemaLayout layout = compileLayout(name, compiled, new ObjectLinkedOpenHashSet<>());
        compiled.forEach((key, value) -> {
            Data data = Preconditions.checkNotNull(structData.get(key));
            data.unit = value.unitCount();
            data.layout = value;
        });
        return layout;
    }

    private SchemaLayout compileLayout(String name, Map<String, SchemaLayout> compiled, Set<String> visiting) {
        Data data = structData.get(name);
        Preconditions.checkArgument(data != null, "Struct type \"%s\" doesn't exist.", name);

        SchemaLayout existing = data.layout;
        if (existing != null) {
            return existing;
        }

        if (compiled.containsKey(name)) {
            return compiled.get(name);
        }

        if (!visiting.add(name)) {
            throw new IllegalArgumentException("Cyclic struct definition: " + String.join(" -> ", visiting) + " -> " + name + ".");
        }

        SchemaLayout layout = SchemaCompiler.compile(name, data.structClass, data.structDef.fields, data.memberLayout,
                nested -> compileLayout(nested, compiled, visiting));
        visiting.remove(name);
        compiled.put(name, layout);
        return layout;
    }

    private ObjectCodec codec(Data data) {
        ObjectCodec codec = data.codec;
        return codec == null ? prepareCodec(data) : codec;
    }

    private synchronized ObjectCodec prepareCodec(Data data) {
        ObjectCodec codec = data.codec;
        if (codec == null) {
            codec = new ObjectCodec(getLayout(data.name));
            data.codec = codec;
        }

        return codec;
    }

    /**
     * @param name Struct name must be valid
     * @param fieldAccessChain The field access chain must be valid
     */
    int getFieldOrdinal(String name, String... fieldAccessChain) {
        return getLayout(name).resolve(fieldAccessChain).ordinal();
    }

    // -----Struct Construction-----

    /**
     * @param name Struct name is not necessarily valid
     * @param args Arguments must match the flattened struct one-by-one
     */
    @Nullable
    Object newStruct(String name, Object... args) {
        Preconditions.checkNotNull(name);
        Preconditions.checkNotNull(args);

        for (Object arg : args) {
            Preconditions.checkNotNull(arg);
        }

        Data data = structData.get(name);
        return data == null ? null : codec(data).create(args);
    }

    // -----Struct Deconstruction-----

    Object[] flattenStruct(Object structInstance) {
        Class<?> structClass = Preconditions.checkNotNull(structInstance).getClass();
        Data data = structDataByClass.get(structClass);
        Preconditions.checkArgument(data != null, "Struct type \"%s\" isn't registered.", structClass);

        return codec(data).flatten(structInstance);
    }

    static class Data {

        private final String name;
        private final Class<?> structClass;
        private final StructDef structDef;
        private final MemberLayout memberLayout;
        private volatile int unit;
        private volatile @Nullable SchemaLayout layout;
        private volatile @Nullable ObjectCodec codec;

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
