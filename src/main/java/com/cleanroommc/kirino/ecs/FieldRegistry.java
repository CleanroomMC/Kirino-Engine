package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.KirinoCommonCore;
import com.cleanroommc.kirino.utils.PrimitiveTypeUtils;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Maps Java field types and registry names to scalar or struct definitions.
 *
 * <p>During bootstrap, definitions can refer to structs registered later in that stage.
 * Lock validates that each definition matches its Java class before component compilation.</p>
 */
class FieldRegistry {

    final StructRegistry structRegistry;

    FieldRegistry(StructRegistry structRegistry) {
        this.structRegistry = structRegistry;
    }

    private final Map<String, Data> fieldData = new Object2ObjectOpenHashMap<>();
    private final Map<Class<?>, Data> fieldDataByClass = new Reference2ObjectOpenHashMap<>();

    private boolean lockRegistry = false;

    /**
     * Registers one field definition by name and exact class during bootstrap.
     *
     * @param name Unique registry name
     * @param clazz Java class represented by the definition
     * @param fieldDef Scalar shape or named struct definition
     * @throws IllegalStateException If registration is closed or the name is taken
     * @throws IllegalArgumentException If the class is already registered
     * @throws NullPointerException If an argument is null
     */
    void registerFieldType(String name, Class<?> clazz, FieldDef fieldDef) {
        Preconditions.checkState(!lockRegistry, "The registry is already locked.");
        Preconditions.checkNotNull(name);
        Preconditions.checkState(!fieldData.containsKey(name),
                "Field \"%s\" is already registered.", name);
        Preconditions.checkNotNull(clazz);
        Preconditions.checkNotNull(fieldDef);
        Preconditions.checkArgument(!fieldDataByClass.containsKey(clazz),
                "Field class \"%s\" is already registered.", clazz.getName());

        Data data = new Data(name, clazz, fieldDef);
        fieldData.put(name, data);
        fieldDataByClass.put(clazz, data);

        KirinoCommonCore.LOGGER.info("Registered field {} of type {} ", name, clazz.getSimpleName());
    }

    /**
     * Validates class bindings and closes registration.
     *
     * @throws IllegalStateException If the registry is already locked
     * @throws IllegalArgumentException If a definition resolves to an incompatible or unknown Java type
     */
    void lock() {
        Preconditions.checkState(!lockRegistry, "The registry is already locked.");

        for (Data data : fieldData.values()) {
            FieldDef definition = data.definition;
            Class<?> expected = definition.fieldKind == FieldKind.SCALAR ? definition.requireScalarType().clazz
                    : structRegistry.getLayout(definition.requireStructTypeName()).javaClass();
            Preconditions.checkArgument(data.clazz == expected,
                    "Field type \"%s\" has an incompatible Java class.", data.name);
        }

        lockRegistry = true;
    }

    //<editor-fold desc="getters & queries">

    /**
     * Similar to {@link #fieldTypeExists(Class)} but accepts a class string instead to avoid class loading.
     */
    boolean fieldTypeExistsByClassName(String className) {
        Preconditions.checkNotNull(className);

        return getFieldTypeNameByClassName(className) != null;
    }

    boolean fieldTypeExists(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        return fieldDataByClass.containsKey(clazz);
    }

    boolean fieldTypeExists(String name) {
        Preconditions.checkNotNull(name);

        return fieldData.containsKey(name);
    }

    /**
     * Similar to {@link #getFieldTypeName(Class)} but accepts a class string instead to avoid class loading.
     */
    @Nullable
    String getFieldTypeNameByClassName(String className) {
        Preconditions.checkNotNull(className);

        for (Data data : fieldDataByClass.values()) {
            if (data.clazz.getName().equals(className)) {
                return data.name;
            }
        }

        return null;
    }

    @Nullable
    String getFieldTypeName(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        Data data = fieldDataByClass.get(clazz);
        return data == null ? null : data.name;
    }

    @Nullable
    Class<?> getFieldClass(String name) {
        Preconditions.checkNotNull(name);

        Data data = fieldData.get(name);
        return data == null ? null : data.clazz;
    }

    @Nullable
    FieldDef getFieldDef(String name) {
        Preconditions.checkNotNull(name);

        Data data = fieldData.get(name);
        return data == null ? null : data.definition;
    }

    @Nullable
    FieldDef getFieldDef(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        Data data = fieldDataByClass.get(clazz);
        return data == null ? null : data.definition;
    }
    //</editor-fold>

    // -----Field Construction-----

    /**
     * @param name Field name is not necessarily valid
     * @param args Arguments must match the flattened field one-by-one
     */
    @Nullable
    Object newField(String name, Object... args) {
        Preconditions.checkNotNull(name);
        Preconditions.checkNotNull(args);

        for (Object arg : args) {
            Preconditions.checkNotNull(arg);
        }

        FieldDef fieldDef = getFieldDef(name);
        if (fieldDef == null) {
            return null;
        }

        if (fieldDef.fieldKind == FieldKind.SCALAR) {
            return fieldDef.requireScalarType().newScalar(args);
        } else if (fieldDef.fieldKind == FieldKind.STRUCT) {
            return structRegistry.newStruct(fieldDef.requireStructTypeName(), args);
        }

        return null;
    }

    // -----Field Deconstruction-----

    Object[] flattenField(Object fieldInstance) {
        Preconditions.checkNotNull(fieldInstance);

        Class<?> fieldClass = fieldInstance.getClass();
        if (PrimitiveTypeUtils.isWrappedPrimitive(fieldClass)) {
            // use the primitive type registered during ECS bootstrap
            fieldClass = Preconditions.checkNotNull(PrimitiveTypeUtils.toPrimitive(fieldClass));
        }

        FieldDef fieldDef = getFieldDef(fieldClass);
        Preconditions.checkArgument(fieldDef != null,
                "Field type \"%s\" isn't registered.", fieldInstance.getClass());

        if (fieldDef.fieldKind == FieldKind.SCALAR) {
            return fieldDef.requireScalarType().flattenScalar(fieldInstance);
        } else if (fieldDef.fieldKind == FieldKind.STRUCT) {
            return structRegistry.flattenStruct(fieldInstance);
        }

        throw new IllegalStateException("Invalid field kind."); // impossible
    }

    private record Data(String name, Class<?> clazz, FieldDef definition) {
    }
}
