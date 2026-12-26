package com.cleanroommc.kirino.ecs;

import com.cleanroommc.common.CleanroomEnvironment;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import net.minecraftforge.fml.relauncher.Side;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.openjdk.jmh.annotations.*;

import java.util.SplittableRandom;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
@Fork(1)
public class PackedStorageBenchmark {

    @Param({"SOA", "PACKED", "GROUPED", "HYBRID"})
    public String layout;

    @Param({"524288"})
    public int rows;

    private PrimitiveArray ids;
    private PrimitiveArray x;
    private PrimitiveArray y;
    private PrimitiveArray z;
    private PrimitiveArray[] matrix;
    private int[] order;

    @Setup
    public void setup() {
        CleanroomEnvironment.setSide(Side.CLIENT);
        Class<? extends CleanComponent> type = switch (layout) {
            case "SOA" -> Separate.class;
            case "PACKED" -> Together.class;
            case "GROUPED" -> Grouped.class;
            case "HYBRID" -> Hybrid.class;
            default -> throw new IllegalArgumentException("Unknown layout.");
        };

        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        fields.registerFieldType("int", int.class, new FieldDef(ScalarType.INT));
        fields.registerFieldType("vec3", Vector3f.class, new FieldDef(ScalarType.VEC3));
        fields.registerFieldType("mat4", Matrix4f.class, new FieldDef(ScalarType.MAT4));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("value", type, new MemberLayout("id", "position", "matrix"), "int", "vec3", "mat4");
        registry.lock();
        SchemaLayout schema = registry.getLayout(type);
        ColumnBinding binding = new ColumnBinding(schema, registry.getCodec(type), rows, 0);
        ids = binding.column(schema.resolve("id"));
        x = binding.column(schema.resolve("position", "x"));
        y = binding.column(schema.resolve("position", "y"));
        z = binding.column(schema.resolve("position", "z"));
        matrix = new PrimitiveArray[16];
        for (int i = 0; i < matrix.length; i++) {
            matrix[i] = binding.column(schema.resolve("matrix", "m" + i / 4 + i % 4));
        }

        order = new int[rows];
        SplittableRandom random = new SplittableRandom(42);
        for (int row = 0; row < rows; row++) {
            int other = random.nextInt(row + 1);
            order[row] = order[other];
            order[other] = row;
            ids.setInt(row, row);
            x.setFloat(row, row + 1);
            y.setFloat(row, row + 2);
            z.setFloat(row, row + 3);
            for (int i = 0; i < matrix.length; i++) {
                matrix[i].setFloat(row, row + i);
            }
        }

        long sum = (long) rows * (rows - 1) / 2;
        if (singleColumn() != sum || scanHot() != 4 * sum + 6L * rows
                || randomHot() != scanHot() || randomFull() != 20 * sum + 126L * rows) {
            throw new IllegalStateException("Incorrect storage checksum.");
        }
    }

    @Benchmark
    public long singleColumn() {
        long sum = 0;
        for (int row = 0; row < rows; row++) {
            sum += ids.getInt(row);
        }

        return sum;
    }

    @Benchmark
    public double scanHot() {
        double sum = 0;
        for (int row = 0; row < rows; row++) {
            sum += hot(row);
        }

        return sum;
    }

    @Benchmark
    public double randomHot() {
        double sum = 0;
        for (int row : order) {
            sum += hot(row);
        }

        return sum;
    }

    @Benchmark
    public double randomFull() {
        double sum = 0;
        for (int row : order) {
            sum += hot(row);
            for (PrimitiveArray column : matrix) {
                sum += column.getFloat(row);
            }
        }

        return sum;
    }

    private double hot(int row) {
        return (double) ids.getInt(row) + x.getFloat(row) + y.getFloat(row) + z.getFloat(row);
    }

    static class Separate implements CleanComponent {

        int id;
        @Nullable Vector3f position;
        @Nullable Matrix4f matrix;
    }

    static class Together implements CleanComponent {

        @Packed
        int id;
        @Packed
        @Nullable Vector3f position;
        @Packed
        @Nullable Matrix4f matrix;
    }

    static class Grouped implements CleanComponent {

        @Packed(group = 1)
        int id;
        @Packed(group = 1)
        @Nullable Vector3f position;
        @Packed(group = 2)
        @Nullable Matrix4f matrix;
    }

    static class Hybrid implements CleanComponent {

        @Packed
        int id;
        @Packed
        @Nullable Vector3f position;
        @Nullable Matrix4f matrix;
    }
}
