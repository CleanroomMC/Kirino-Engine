package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import org.joml.*;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class DirectStorageTest {

    private static ComponentRegistry registry() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        ScalarType[] scalars = ScalarType.values();
        String[] names = new String[scalars.length];
        for (int i = 0; i < scalars.length; i++) {
            names[i] = scalars[i].name();
            fields.registerFieldType(names[i], scalars[i].clazz, new FieldDef(scalars[i]));
        }

        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("all", All.class,
                new MemberLayout("b", "s", "i", "l", "f", "d", "flag", "v2", "v3", "v4", "m3", "m4", "iv2", "iv3", "iv4"), names);
        registry.lock();
        return registry;
    }

    private static Object[] values(int seed) {
        Object[] values = new Object[50];
        values[0] = (byte) seed;
        values[1] = (short) (seed + 100);
        values[2] = seed + 1000;
        values[3] = 100000L + seed;
        values[4] = seed + 0.25f;
        values[5] = seed + 0.125d;
        values[6] = seed % 2 == 0;
        for (int i = 7; i < 41; i++) {
            values[i] = seed * 100f + i;
        }

        for (int i = 41; i < values.length; i++) {
            values[i] = Integer.MIN_VALUE + seed * 100 + i;
        }

        return values;
    }

    private static CleanComponent[] allPayload(ComponentRegistry registry, Object[] values) {
        CleanComponent component = registry.newComponent("all", values);
        assertNotNull(component);
        return new CleanComponent[]{component};
    }

    public static class All implements CleanComponent {

        public byte b;
        public short s;
        public int i;
        public long l;
        public float f;
        public double d;
        public boolean flag;
        public @Nullable Vector2f v2;
        public @Nullable Vector3f v3;
        public @Nullable Vector4f v4;
        public @Nullable Matrix3f m3;
        public @Nullable Matrix4f m4;
        public @Nullable Vector2i iv2;
        public @Nullable Vector3i iv3;
        public @Nullable Vector4i iv4;
    }

    public static class Child {

        public int id;
        public @Nullable Vector3f position;
    }

    public static class Pair implements CleanComponent {

        public @Nullable Child a;
        public @Nullable Child b;
    }

    public static class Other implements CleanComponent {

        public float value;
    }

    public static class Boxed implements CleanComponent {

        public @Nullable Integer value;
    }

    @Test
    void testColumnsSurviveResize() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 1);
        PrimitiveArray[] columns = registry.getLayout(All.class).columns().stream()
                .map(column -> pool.getArray(All.class, column)).toArray(PrimitiveArray[]::new);
        Object[] first = values(1);
        pool.addEntity(1000, allPayload(registry, first));
        pool.addEntity(1001, allPayload(registry, values(2)));
        for (int i = 2; i < 10; i++) {
            pool.addEntity(1000 + i, allPayload(registry, values(i + 1)));
        }

        int grownCapacity = pool.getCurrentSize();
        for (int i = 0; i < columns.length; i++) {
            assertSame(columns[i], pool.getArray(All.class, registry.getLayout(All.class).columns().get(i)));
            assertEquals(grownCapacity, columns[i].length());
        }

        assertEquals(1003, columns[2].getInt(2));
        columns[2].setInt(0, 99);
        assertEquals(99, ((All) pool.getComponent(1000, All.class)).i);
        for (int i = 9; i >= 2; i--) {
            pool.removeEntity(1000 + i);
        }

        assertEquals(grownCapacity, columns[0].length());
        pool.trimCapacity();
        assertEquals(4, pool.getCurrentSize());
        for (int i = 0; i < columns.length; i++) {
            assertSame(columns[i], pool.getArray(All.class, registry.getLayout(All.class).columns().get(i)));
            assertEquals(4, columns[i].length());
        }

        assertThrows(IndexOutOfBoundsException.class, () -> columns[2].getInt(4));
        pool.addEntity(2000, allPayload(registry, values(4)));
        assertEquals(1004, columns[2].getInt(2));
        assertEquals(99, columns[2].getInt(0));
        first[2] = 99;
        assertArrayEquals(first, registry.flattenComponent(pool.getComponent(1000, All.class)));
        assertArrayEquals(values(2), registry.flattenComponent(pool.getComponent(1001, All.class)));
        assertArrayEquals(values(4), registry.flattenComponent(pool.getComponent(2000, All.class)));
    }

    @Test
    void testScalarTransferAtNonzeroRows() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 2);
        for (int i = 0; i < 2; i++) {
            Object[] input = values(i + 1);
            CleanComponent value = registry.newComponent("all", input);
            assertNotNull(value);
            pool.addEntity(1000 + i, new CleanComponent[]{value});
            CleanComponent output = pool.getComponent(1000 + i, All.class);
            assertArrayEquals(input, registry.flattenComponent(output));
            All original = (All) value;
            All copy = (All) output;
            assertNotSame(original.v3, copy.v3);
            assertNotSame(original.iv3, copy.iv3);
            assertNotSame(original.m4, copy.m4);
            assertNotNull(original.m4);
            assertNotNull(copy.m4);
            assertEquals(original.m4.m12(), copy.m4.m12(), 0f);
        }

        Object[] special = values(3);
        special[4] = -0.0f;
        special[5] = Double.POSITIVE_INFINITY;
        special[9] = Float.NaN;
        special[10] = Float.NEGATIVE_INFINITY;
        CleanComponent specialValue = registry.newComponent("all", special);
        assertNotNull(specialValue);
        pool.setComponent(1001, specialValue);
        assertArrayEquals(special, registry.flattenComponent(pool.getComponent(1001, All.class)));
        assertThrows(IllegalStateException.class, () -> pool.getArray(All.class, "i").getFloat(0));
        assertThrows(IllegalStateException.class, () -> pool.getArray(All.class, "i").setFloat(0, 1f));
    }

    @Test
    void testIntegerVectorColumns() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 1);
        pool.addEntity(1, allPayload(registry, values(0)));
        pool.getArray(All.class, "iv2", "y").setInt(0, Integer.MAX_VALUE);
        pool.getArray(All.class, "iv3", "z").setInt(0, -16_777_217);
        pool.getArray(All.class, "iv4", "w").setInt(0, Integer.MIN_VALUE);
        All copy = (All) pool.getComponent(1, All.class);
        assertNotNull(copy.iv2);
        assertNotNull(copy.iv3);
        assertNotNull(copy.iv4);
        assertEquals(Integer.MAX_VALUE, copy.iv2.y);
        assertEquals(-16_777_217, copy.iv3.z);
        assertEquals(Integer.MIN_VALUE, copy.iv4.w);
        assertThrows(IllegalStateException.class, () -> pool.getArray(All.class, "iv3", "x").getFloat(0));
    }

    @Test
    void testNestedValuesStayIndependent() {
        StructRegistry structs = new StructRegistry();
        structs.registerStructType("child", Child.class, new MemberLayout("id", "position"),
                new StructDef(new FieldDef(ScalarType.INT), new FieldDef(ScalarType.VEC3)));
        structs.lock();
        FieldRegistry fields = new FieldRegistry(structs);
        fields.registerFieldType("child", Child.class, new FieldDef("child"));
        fields.registerFieldType("float", float.class, new FieldDef(ScalarType.FLOAT));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("pair", Pair.class, new MemberLayout("a", "b"), "child", "child");
        registry.registerComponent("other", Other.class, new MemberLayout("value"), "float");
        registry.lock();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Pair.class, Other.class), 1);
        Pair pair = (Pair) registry.newComponent("pair", 1000, 1f, 2f, 3f, 2000, 4f, 5f, 6f);
        assertNotNull(pair);
        Other other = new Other();
        other.value = 99;
        pool.addEntity(1, new CleanComponent[]{other, pair});
        Pair output = (Pair) pool.getComponent(1, Pair.class);
        assertNotSame(output.a, output.b);
        assertNotNull(output.a);
        assertEquals(1000, output.a.id);
        assertNotNull(output.b);
        assertEquals(2000, output.b.id);
        assertEquals(99f, pool.getArray(Other.class, "value").getFloat(0), 0f);
        Object[] before = registry.flattenComponent(output);
        pair.b = null;
        assertThrows(IllegalArgumentException.class, () -> pool.setComponent(1, pair));
        assertArrayEquals(before, registry.flattenComponent(pool.getComponent(1, Pair.class)));
        assertThrows(IllegalArgumentException.class, () -> pool.addEntity(2, new CleanComponent[]{other, pair}));
        assertFalse(pool.containsEntity(2));
        assertEquals(1, pool.getRows().limit);
        pair.b = new Child();
        pair.b.position = new Vector3f();
        pool.addEntity(2, new CleanComponent[]{pair, other});
        assertEquals(2, pool.getRows().limit);
    }

    @Test
    void testRowRemovalPreservesLiveData() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 0);
        for (int i = 0; i < 6; i++) {
            pool.addEntity(i, allPayload(registry, values(i)));
        }

        pool.removeEntity(1);
        pool.removeEntity(3);
        pool.removeEntity(5);
        pool.removeEntity(4);
        assertEquals(3, pool.getRows().limit);
        assertFalse(pool.getRows().isOccupied(1));
        assertTrue(pool.getRows().isOccupied(0));
        assertTrue(pool.getRows().isOccupied(2));
        assertTrue(pool.getCurrentSize() >= 3);
        assertEquals(1002, ((All) pool.getComponent(2, All.class)).i);
        pool.addEntity(9, allPayload(registry, values(9)));
        assertEquals(9, pool.getEntityID(1));
        for (int row = 0; row < pool.getRows().limit; row++) {
            assertTrue(pool.getRows().isOccupied(row));
        }

        assertThrows(IllegalArgumentException.class, () -> pool.removeEntity(3));
        assertThrows(IllegalArgumentException.class, () -> pool.getComponent(3, All.class));
        assertThrows(IllegalArgumentException.class,
                () -> pool.addEntity(9, allPayload(registry, values(1))));
    }

    @Test
    void testInvalidInsertPreservesRows() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 1);
        assertThrows(IllegalArgumentException.class, () -> pool.addEntity(1, new CleanComponent[0]));
        assertThrows(IllegalArgumentException.class, () -> pool.addEntity(1, new CleanComponent[]{new Other()}));
        assertFalse(pool.containsEntity(1));
        pool.addEntity(1, allPayload(registry, values(1)));
        assertEquals(1, pool.getRows().limit);
    }

    @Test
    void testInsertDoesNotRetainInputArray() {
        ComponentRegistry registry = registry();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(All.class), 2);
        All first = (All) registry.newComponent("all", values(1));
        All second = (All) registry.newComponent("all", values(2));
        assertNotNull(first);
        assertNotNull(second);
        CleanComponent[] payload = {first};
        pool.addEntity(1, payload);
        assertSame(first, payload[0]);
        payload[0] = second;
        pool.addEntity(2, payload);
        first.i = -1;
        assertNotNull(first.v3);
        first.v3.x = -2;
        second.i = -3;
        Arrays.fill(payload, null);
        assertArrayEquals(values(1), registry.flattenComponent(pool.getComponent(1, All.class)));
        assertArrayEquals(values(2), registry.flattenComponent(pool.getComponent(2, All.class)));
    }

    @Test
    void testFailedInsertClearsScratch() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        fields.registerFieldType("float", float.class, new FieldDef(ScalarType.FLOAT));
        fields.registerFieldType("int", int.class, new FieldDef(ScalarType.INT));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("other", Other.class, new MemberLayout("value"), "float");
        registry.registerComponent("boxed", Boxed.class, new MemberLayout("value"), "int");
        registry.lock();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Other.class, Boxed.class), 1);
        Other other = new Other();
        other.value = 7;
        Boxed boxed = new Boxed();
        boxed.value = 1000;
        assertThrows(NullPointerException.class, () -> pool.addEntity(1, null));
        assertThrows(NullPointerException.class, () -> pool.addEntity(1, new CleanComponent[]{other, null}));
        assertThrows(IllegalArgumentException.class, () -> pool.addEntity(1, new CleanComponent[]{other, other}));
        assertThrows(IllegalArgumentException.class, () -> pool.addEntity(1, new CleanComponent[]{other}));
        assertEquals(0, pool.getRows().limit);
        assertFalse(pool.containsEntity(1));
        pool.addEntity(1, new CleanComponent[]{boxed, other});
        assertEquals(1000, ((Boxed) pool.getComponent(1, Boxed.class)).value);
        assertEquals(7f, ((Other) pool.getComponent(1, Other.class)).value, 0f);
        assertEquals(1, pool.getRows().limit);
    }

    @Test
    void testRejectsNullBoxedFields() {
        FieldRegistry fields = new FieldRegistry(new StructRegistry());
        fields.registerFieldType("int", int.class, new FieldDef(ScalarType.INT));
        fields.lock();
        ComponentRegistry registry = new ComponentRegistry(fields);
        registry.registerComponent("boxed", Boxed.class, new MemberLayout("value"), "int");
        registry.lock();
        HeapArrayArchetypePool pool = new HeapArrayArchetypePool(registry, List.of(Boxed.class), 1);
        Boxed boxed = new Boxed();
        boxed.value = 1000;
        pool.addEntity(1, new CleanComponent[]{boxed});
        assertEquals(1000, ((Boxed) pool.getComponent(1, Boxed.class)).value);
        boxed.value = null;
        assertThrows(IllegalArgumentException.class, () -> pool.setComponent(1, boxed));
        assertEquals(1000, pool.getArray(Boxed.class, "value").getInt(0));
    }

    @Test
    void testScalarOrderAndTypeChecks() {
        assertNull(ScalarType.INT.newScalar(1L));
        assertNull(ScalarType.VEC3.newScalar(1f, 2f));
        assertNull(ScalarType.VEC3.newScalar(1f, "wrong", 3f));
        assertNull(ScalarType.IVEC3.newScalar(1, 2f, 3));
        Vector4f vector = (Vector4f) ScalarType.VEC4.newScalar(1f, 2f, 3f, 4f);
        assertNotNull(vector);
        assertEquals(1f, vector.x, 0f);
        assertEquals(4f, vector.w, 0f);
        assertEquals(3, ScalarType.VEC4.ordinalOffsetOfField("w"));
    }
}
