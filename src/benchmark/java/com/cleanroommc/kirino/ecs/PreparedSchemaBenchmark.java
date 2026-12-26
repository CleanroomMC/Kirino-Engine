package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.*;

import java.util.Arrays;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.NANOSECONDS)
@State(Scope.Thread)
@Warmup(iterations = 5, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class PreparedSchemaBenchmark {

    private StructRegistry prepared;
    private LegacyStructRegistry legacy;
    private Root instance;
    private Object[] values;
    private String[][] paths;
    private int cursor;

    @Setup
    public void setup() {
        com.cleanroommc.common.CleanroomEnvironment.setSide(net.minecraftforge.fml.relauncher.Side.CLIENT);
        prepared = new StructRegistry();
        legacy = new LegacyStructRegistry();
        MemberLayout leafMembers = new MemberLayout("count", "position");
        StructDef leaf = new StructDef(new FieldDef(ScalarType.INT), new FieldDef(ScalarType.VEC3));
        MemberLayout rootMembers = new MemberLayout("id", "first", "second", "mass");
        StructDef root = new StructDef(
                new FieldDef(ScalarType.INT),
                new FieldDef("leaf"),
                new FieldDef("leaf"),
                new FieldDef(ScalarType.FLOAT));
        prepared.registerStructType("leaf", Leaf.class, leafMembers, leaf);
        prepared.registerStructType("root", Root.class, rootMembers, root);
        legacy.registerStructType("leaf", Leaf.class, leafMembers, leaf);
        legacy.registerStructType("root", Root.class, rootMembers, root);
        prepared.lock();
        legacy.lock();
        values = new Object[]{7, 9, 1f, 2f, 3f, 11, 4f, 5f, 6f, 8f};
        instance = (Root) Preconditions.checkNotNull(prepared.newStruct("root", values));
        if (!Arrays.equals(legacy.flattenStruct(instance), prepared.flattenStruct(instance))) {
            throw new IllegalStateException("Different conversion order.");
        }

        paths = new String[][]{{"first", "position", "x"}, {"second", "position", "z"}};
        for (String[] path : paths) {
            if (legacy.getFieldOrdinal("root", path) != prepared.getFieldOrdinal("root", path)) {
                throw new IllegalStateException("Different field ordinal.");
            }
        }

        legacy.newStruct("root", values);
    }

    @Benchmark
    public int legacyPath() {
        return legacy.getFieldOrdinal("root", paths[cursor++ & 1]);
    }

    @Benchmark
    public int preparedPath() {
        return prepared.getFieldOrdinal("root", paths[cursor++ & 1]);
    }

    @Benchmark
    public Object[] legacyFlatten() {
        return legacy.flattenStruct(instance);
    }

    @Benchmark
    public Object[] preparedFlatten() {
        return prepared.flattenStruct(instance);
    }

    @Benchmark
    @Nullable
    public Object legacyCreate() {
        return legacy.newStruct("root", values);
    }

    @Benchmark
    @Nullable
    public Object preparedCreate() {
        return prepared.newStruct("root", values);
    }

    public static class Leaf {

        public int count;
        public @Nullable Vector3f position;
    }

    public static class Root {

        public int id;
        public @Nullable Leaf first;
        public @Nullable Leaf second;
        public float mass;
    }
}
