package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.cleanroommc.kirino.ecs.api.component.scan.event.ComponentScanningEvent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArrayType;
import org.joml.Matrix3f;
import org.joml.Vector3f;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.classfile.CodeBuilder;
import java.lang.constant.ClassDesc;
import java.util.List;

import static java.lang.constant.ConstantDescs.CD_int;
import static java.lang.constant.ConstantDescs.CD_void;
import static java.lang.constant.MethodTypeDesc.of;
import static org.junit.jupiter.api.Assertions.*;

class PackedStorageTest {

    private static FieldRegistry fields() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        for (ScalarType type : ScalarType.values()) {
            fields.registerFieldType(type.name(), type.clazz, new FieldDef(type));
        }

        fields.lock();
        return fields;
    }

    private static ComponentRegistry registry() {
        ComponentRegistry registry = new ComponentRegistry(fields());
        registry.registerComponent("mixed", Mixed.class,
                new MemberLayout("b", "s", "plain", "i", "l", "f", "d", "flag", "position", "basis"),
                "BYTE", "SHORT", "INT", "INT", "LONG", "FLOAT", "DOUBLE", "BOOL", "VEC3", "MAT3");
        registry.registerComponent("extra", Extra.class, new MemberLayout("i"), "INT");
        registry.lock();
        return registry;
    }

    private static Mixed value(int i) {
        Mixed value = new Mixed();
        value.b = (byte) i;
        value.s = (short) (i * -5);
        value.plain = i + 11;
        value.i = i;
        value.l = i * 5000000000L;
        value.f = i + 0.5f;
        value.d = -2.5d * i;
        value.flag = i % 2 != 0;
        value.position = new Vector3f(i, i + 1, i + 2);
        value.basis = new Matrix3f().scaling(i + 1);
        return value;
    }

    static class Mixed implements CleanComponent {

        @Packed
        byte b;
        @Packed(group = 1)
        short s;
        int plain;
        @Packed
        int i;
        @Packed(group = 1)
        long l;
        @Packed
        float f;
        @Packed(group = 1)
        double d;
        @Packed
        boolean flag;
        @Packed(group = 1)
        @Nullable Vector3f position;
        @Packed(group = Integer.MAX_VALUE)
        @Nullable Matrix3f basis;
    }

    static class Extra implements CleanComponent {

        @Packed
        int i;
    }

    static class Child {

        @Packed(group = 5)
        int id;
        float weight;
    }

    static class Pair implements CleanComponent {

        @Nullable Child a;
        @Packed(group = 1)
        @Nullable Child b;
    }

    static class Invalid implements CleanComponent {

        @Packed(group = -1)
        int value;
    }

    static class Base {

        @Packed(group = 7)
        private @Nullable Integer counter;
    }

    static class Derived extends Base implements CleanComponent {
    }

    record IntPool(HeapArrayColumn column) implements PackedDataPool {

        int get(int offset) {
            return column.getInt(offset / Integer.BYTES);
        }

        void put(int offset, int value) {
            column.setInt(offset / Integer.BYTES, value);
        }

        @Override
        public void bindColumns(@Nullable PrimitiveArray @NonNull [] columns) {
            columns[0] = column;
        }

        @Override
        public void copyTo(int sourceRow, @NonNull RowStorage destination, int targetRow) {
            column.copyTo(sourceRow, ((IntPool) destination).column, targetRow);
        }

        @Override
        @NonNull
        public Object resizedStorage(int length) {
            return column.resizedStorage(length);
        }

        @Override
        public void replaceStorage(@NonNull Object replacement, int length) {
            column.replaceStorage(replacement, length);
        }

        @Override
        @NonNull
        public Object detachStorage() {
            return column.detachStorage();
        }
    }

    private static final class IntBackend implements PackedStorageBackend {

        private static final ClassDesc BINDING = ColumnBinding.class.describeConstable().orElseThrow();
        private static final ClassDesc STORAGE = RowStorage[].class.describeConstable().orElseThrow();
        private static final ClassDesc POOL = IntPool.class.describeConstable().orElseThrow();

        @Override
        @NonNull
        public PackedDataPool createPool(@NonNull PackedLayout layout, int capacity) {
            assertEquals(Integer.BYTES, layout.stride());
            return new IntPool(new HeapArrayColumn(new int[capacity]));
        }

        @Override
        @NonNull
        public ClassDesc storageType() {
            return POOL;
        }

        @Override
        public void emitGroupArguments(@NonNull CodeBuilder code, int slot) {
            code.aload(0).aload(1).getfield(BINDING, "storage", STORAGE)
                    .loadConstant(slot).aaload().checkcast(POOL).iload(2).loadConstant(Integer.BYTES).imul();
        }

        @Override
        public void emitLoad(@NonNull CodeBuilder code, @NonNull FlattenedScalarType type) {
            assertSame(FlattenedScalarType.INT, type);
            code.invokevirtual(POOL, "get", of(CD_int, CD_int));
        }

        @Override
        public void emitStore(@NonNull CodeBuilder code, @NonNull FlattenedScalarType type) {
            assertSame(FlattenedScalarType.INT, type);
            code.invokevirtual(POOL, "put", of(CD_void, CD_int, CD_int));
        }
    }

    @Test
    void testBackendIsolation() {
        ComponentRegistry registry = registry();
        SchemaLayout layout = registry.getLayout(Extra.class);
        ObjectCodec standard = registry.getCodec(Extra.class);
        ObjectCodec custom = new ObjectCodec(layout, new AccessHandlePool(), new IntBackend());
        ColumnBinding first = new ColumnBinding(layout, standard, 2, 0);
        ColumnBinding second = new ColumnBinding(layout, custom, 2, 0);
        assertInstanceOf(IntPool.class, second.storage[0]);

        Extra value = new Extra();
        value.i = 17;
        custom.write(value, second, 1);
        assertEquals(17, second.getInt(0, 1));
        assertEquals(17, ((Extra) standard.read(second, 1)).i);

        RowStorage.resizeAll(second.storage, 4);
        assertEquals(17, ((Extra) custom.read(second, 1)).i);
        value.i = 42;
        standard.write(value, second, 3);
        assertEquals(42, ((Extra) custom.read(second, 3)).i);
        custom.write(value, first, 0);
        assertEquals(42, ((Extra) standard.read(first, 0)).i);
        assertEquals(42, ((Extra) custom.read(first, 0)).i);
    }

    @Test
    void testGroupsPreserveOrdinals() {
        ComponentRegistry registry = registry();
        SchemaLayout layout = registry.getLayout(Mixed.class);
        ColumnBinding binding = new ColumnBinding(layout, registry.getCodec(Mixed.class), 3, 0);
        assertEquals(20, layout.unitCount());
        assertEquals(4, binding.storage.length);
        assertEquals(3, layout.packedLayouts().size());
        PrimitiveArray plain = binding.column(layout.resolve("plain"));
        assertSame(plain, binding.storage[3]);
        assertInstanceOf(HeapArrayColumn.class, plain);
        for (int i = 0; i < 3; i++) {
            assertInstanceOf(PackedDataPool.class, binding.storage[i]);
            for (PackedLayout.Field field : layout.packedLayouts().get(i).fields()) {
                assertInstanceOf(HeapByteBufferColumn.class, binding.column(field.column()));
            }
        }

        PackedLayout first = layout.packedLayouts().getFirst();
        assertEquals(0, first.group());
        assertEquals(10, first.stride());
        assertEquals(List.of(0, 1, 5, 9), first.fields().stream().map(PackedLayout.Field::offset).toList());
        assertEquals(List.of(0, 3, 5, 7), first.fields().stream().map(f -> f.column().ordinal()).toList());
        assertEquals(30, layout.packedLayouts().get(1).stride());
        assertEquals(36, layout.packedLayouts().get(2).stride());
        assertEquals(Integer.MAX_VALUE, layout.resolve("basis", "m21").packedGroup());
        assertEquals(1, layout.resolve("position", "x").packedGroup());
        assertEquals(1, layout.resolve("i").typeIndex());
        assertSame(binding.column(layout.columns().get(3)), binding.column(layout.resolve("i")));
        assertThrows(IllegalArgumentException.class, () -> binding.column(registry.getLayout(Extra.class).resolve("i")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"plain", "i"})
    void testColumnsStayLiveAfterResize(String field) {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Mixed.class), 0);
        SchemaLayout.Column descriptor = registry.getLayout(Mixed.class).resolve(field);
        PrimitiveArray column = pool.getArray(Mixed.class, descriptor);
        assertSame(PrimitiveArrayType.INT, column.type());
        assertThrows(IllegalStateException.class, () -> column.getFloat(0));
        assertThrows(IllegalStateException.class, () -> column.setFloat(0, 1f));
        assertThrows(IndexOutOfBoundsException.class, () -> column.getInt(0));

        pool.reserveCapacity(16);
        pool.addEntity(1, new CleanComponent[]{value(11)});
        column.setInt(0, 42);
        pool.trimCapacity();
        assertSame(column, pool.getArray(Mixed.class, field));
        assertEquals(2, column.length());
        assertEquals(42, column.getInt(0));
        assertThrows(IndexOutOfBoundsException.class, () -> column.setInt(2, 99));
        column.setInt(0, 73);
        assertEquals(73, registry.flattenComponent(pool.getComponent(1, Mixed.class))[descriptor.ordinal()]);
    }

    @Test
    void testUnalignedPrimitivesRoundTrip() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Mixed.class), 2);
        Mixed first = value(5);
        Mixed second = value(37);
        pool.addEntity(1, new CleanComponent[]{first});
        pool.addEntity(2, new CleanComponent[]{second});
        assertArrayEquals(registry.flattenComponent(first), registry.flattenComponent(pool.getComponent(1, Mixed.class)));
        assertArrayEquals(registry.flattenComponent(second), registry.flattenComponent(pool.getComponent(2, Mixed.class)));
        pool.getArray(Mixed.class, "b").setByte(1, Byte.MIN_VALUE);
        pool.getArray(Mixed.class, "s").setShort(1, Short.MIN_VALUE);
        pool.getArray(Mixed.class, "i").setInt(1, Integer.MIN_VALUE);
        pool.getArray(Mixed.class, "l").setLong(1, Long.MAX_VALUE);
        pool.getArray(Mixed.class, "f").setFloat(1, -0f);
        pool.getArray(Mixed.class, "d").setDouble(1, Double.NEGATIVE_INFINITY);
        pool.getArray(Mixed.class, "flag").setBool(1, false);
        pool.getArray(Mixed.class, "position", "y").setFloat(1, 55f);
        pool.getArray(Mixed.class, "basis", "m21").setFloat(1, 101f);
        Mixed copy = (Mixed) pool.getComponent(2, Mixed.class);
        assertEquals(Byte.MIN_VALUE, copy.b);
        assertEquals(Short.MIN_VALUE, copy.s);
        assertEquals(Integer.MIN_VALUE, copy.i);
        assertEquals(Long.MAX_VALUE, copy.l);
        assertEquals(-0f, copy.f);
        assertEquals(Double.NEGATIVE_INFINITY, copy.d);
        assertFalse(copy.flag);
        assertNotNull(copy.position);
        assertEquals(55f, copy.position.y);
        assertNotNull(copy.basis);
        assertEquals(101f, copy.basis.m21());
        assertEquals(second.plain, copy.plain);
        assertArrayEquals(registry.flattenComponent(first), registry.flattenComponent(pool.getComponent(1, Mixed.class)));
        assertEquals(37, second.i);
        pool.setComponent(2, first);
        assertArrayEquals(registry.flattenComponent(first), registry.flattenComponent(pool.getComponent(2, Mixed.class)));
        String snapshot = pool.getSnapshot();
        assertTrue(snapshot.contains(HeapArrayArchetypePool.class.getSimpleName()));
        assertTrue(snapshot.contains("position.y"));
        assertTrue(snapshot.contains("plain: [16, 16]"));
        assertTrue(snapshot.contains("i: [5, 5]"));
    }

    @Test
    void testResizePreservesReusedRows() {
        ComponentRegistry registry = registry();
        int tooManyRows = PoolCapacity.MAX_CAPACITY / 36 + 1;
        assertThrows(IllegalArgumentException.class, () -> new HeapArrayArchetypePool(registry, List.of(Mixed.class), tooManyRows));
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Mixed.class), 0);
        PrimitiveArray ints = pool.getArray(Mixed.class, "i");
        PrimitiveArray longs = pool.getArray(Mixed.class, "l");
        PrimitiveArray plain = pool.getArray(Mixed.class, "plain");
        assertEquals(0, ints.length());
        for (int i = 0; i < 32; i++) {
            pool.addEntity(100 + i, new CleanComponent[]{value(i)});
        }

        pool.removeEntity(101);
        pool.reserveCapacity(128);
        pool.addEntity(200, new CleanComponent[]{value(71)});
        assertEquals(1, pool.getEntityRow(200));
        assertEquals(71, ints.getInt(1));
        assertEquals(value(71).l, longs.getLong(1));
        assertEquals(value(71).plain, plain.getInt(1));
        assertEquals(31, ints.getInt(31));
        assertEquals(128, ints.length());
        assertThrows(IllegalStateException.class, () -> longs.getInt(0));
        assertThrows(IndexOutOfBoundsException.class, () -> ints.setInt(-1, 0));
        assertThrows(IndexOutOfBoundsException.class, () -> ints.getInt(128));
        assertThrows(IndexOutOfBoundsException.class, () -> ints.setInt(1 << 30, 42));
        assertThrows(IllegalArgumentException.class, () -> pool.reserveCapacity(tooManyRows));
        assertEquals(128, pool.getCurrentSize());
        pool.beginExecution();
        try {
            assertThrows(IllegalStateException.class, () -> pool.reserveCapacity(256));
            assertThrows(IllegalStateException.class, pool::trimCapacity);
        } finally {
            pool.endExecution();
        }

        pool.trimCapacity();
        assertSame(ints, pool.getArray(Mixed.class, "i"));
        assertEquals(64, ints.length());
        assertEquals(64, longs.length());
        assertEquals(64, plain.length());
        assertEquals(31, ints.getInt(31));
        assertEquals(71, ints.getInt(1));
    }

    @Test
    void testMigrationPreservesRawBits() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool source = new HeapArrayArchetypePool(registry, List.of(Mixed.class), 0);
        HeapArrayArchetypePool target = new HeapArrayArchetypePool(registry, List.of(Extra.class, Mixed.class), 0);
        target.addEntity(10, new CleanComponent[]{value(91), new Extra()});
        int floatBits = 0x7fc01234;
        long doubleBits = 0x7ff800000000abcdL;
        for (int i = 0; i < 5; i++) {
            source.addEntity(i, new CleanComponent[]{value(i)});
            source.getArray(Mixed.class, "f").setFloat(i, Float.intBitsToFloat(floatBits + i));
            source.getArray(Mixed.class, "d").setDouble(i, Double.longBitsToDouble(doubleBits + i));
            Extra extra = new Extra();
            extra.i = 200 + i;
            target.addEntityFrom(i, source, extra);
            assertEquals(i + 1, target.getEntityRow(i));
            assertEquals(200 + i, target.getArray(Extra.class, "i").getInt(i + 1));
            assertEquals(floatBits + i, Float.floatToRawIntBits(target.getArray(Mixed.class, "f").getFloat(i + 1)));
            assertEquals(doubleBits + i, Double.doubleToRawLongBits(target.getArray(Mixed.class, "d").getDouble(i + 1)));
            assertArrayEquals(registry.flattenComponent(source.getComponent(i, Mixed.class)),
                    registry.flattenComponent(target.getComponent(i, Mixed.class)));
        }

        source.removeEntity(4);
        target.getArray(Mixed.class, "i").setInt(5, -33);
        source.addEntityFrom(4, target, null);
        assertEquals(-33, source.getArray(Mixed.class, "i").getInt(4));
        assertEquals(91, target.getArray(Mixed.class, "i").getInt(0));
        assertEquals(3, source.getArray(Mixed.class, "i").getInt(3));
    }

    @Test
    void testOuterGroupOverridesInnerGroups() {
        StructRegistry structs = new StructRegistry();
        structs.registerStructType("child", Child.class, new MemberLayout("id", "weight"),
                new StructDef(new FieldDef(ScalarType.INT), new FieldDef(ScalarType.FLOAT)));
        structs.lock();
        FieldRegistry fields = new FieldRegistry(structs);
        fields.registerFieldType("child", Child.class, new FieldDef("child"));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("pair", Pair.class, new MemberLayout("a", "b"), "child", "child");
        registry.lock();
        SchemaLayout layout = registry.getLayout(Pair.class);
        assertEquals(2, layout.packedLayouts().size());
        assertEquals(5, layout.resolve("a", "id").packedGroup());
        assertEquals(PackedLayout.UNPACKED, layout.resolve("a", "weight").packedGroup());
        assertEquals(1, layout.resolve("b", "id").packedGroup());
        assertEquals(1, layout.resolve("b", "weight").packedGroup());
        assertEquals(5, structs.getLayout("child").resolve("id").packedGroup());
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Pair.class), 1);
        CleanComponent pair = registry.newComponent("pair", 101, 1f, 202, 2f);
        assertNotNull(pair);
        pool.addEntity(7, new CleanComponent[]{pair});
        pool.getArray(Pair.class, "b", "weight").setFloat(0, 3f);
        assertArrayEquals(new Object[]{101, 1f, 202, 3f}, registry.flattenComponent(pool.getComponent(7, Pair.class)));
    }

    @Test
    void testInheritedFieldSurvivesRegrowth() {
        ComponentRegistry registry = new ComponentRegistry(fields());
        registry.registerComponent("child", Derived.class, new MemberLayout("counter"), "INT");
        registry.lock();
        assertEquals(7, registry.getLayout(Derived.class).resolve("counter").packedGroup());
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Derived.class), 0);
        PrimitiveArray counter = pool.getArray(Derived.class, "counter");
        CleanComponent first = registry.newComponent("child", 1024);
        assertNotNull(first);
        pool.addEntity(1, new CleanComponent[]{first});
        assertEquals(1024, counter.getInt(0));
        pool.removeEntity(1);
        pool.trimCapacity();
        assertEquals(0, counter.length());
        assertThrows(IndexOutOfBoundsException.class, () -> counter.getInt(0));
        CleanComponent second = registry.newComponent("child", 4096);
        assertNotNull(second);
        pool.addEntity(2, new CleanComponent[]{second});
        assertSame(counter, pool.getArray(Derived.class, "counter"));
        assertEquals(4096, counter.getInt(0));
        counter.setInt(0, 8192);
        assertEquals(8192, ((Base) pool.getComponent(2, Derived.class)).counter);
    }

    @Test
    void testScanRejectsUnregisteredFields() {
        ComponentScanningEvent event = new ComponentScanningEvent();
        event.register("com.cleanroommc.kirino.ecs.apiconsumer");
        FieldRegistry empty = new FieldRegistry(new StructRegistry());
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> ComponentScanningHelper.scanComponentClasses(event, empty));
        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains("@Packed"), error::getMessage);
    }

    @Test
    void testRejectsNegativeGroup() {
        ComponentRegistry registry = new ComponentRegistry(fields());
        assertThrows(IllegalArgumentException.class,
                () -> registry.registerComponent("bad", Invalid.class, new MemberLayout("value"), "INT"));
        assertFalse(registry.componentExists(Invalid.class));
        assertFalse(registry.componentExists("bad"));
    }
}
