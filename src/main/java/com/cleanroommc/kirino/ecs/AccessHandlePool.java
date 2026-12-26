package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared only while compiling a registry. A layout fixes both field order and handle types.
 */
final class AccessHandlePool {

    record Member(MethodHandle getter, MethodHandle setter, @Nullable MethodHandle reference) {
    }

    record Access(Class<?> receiver, MethodHandle constructor, List<Member> members) {
    }

    private final Map<SchemaLayout, Access> resolved = new IdentityHashMap<>();
    private final Map<Class<?>, Class<?>> receivers = new IdentityHashMap<>();

    Access resolve(SchemaLayout layout) {
        return resolved.computeIfAbsent(layout, this::prepare);
    }

    private Class<?> receiver(Class<?> clazz) {
        return receivers.computeIfAbsent(clazz, AccessHandlePool::visibleType);
    }

    /**
     * The codec's loader must resolve each named type to the exact registered class.
     */
    private static Class<?> visibleType(Class<?> clazz) {
        if (clazz.isHidden() || Modifier.isPrivate(clazz.getModifiers())) {
            return Object.class;
        }

        try {
            return MethodHandles.lookup().findClass(clazz.getName()) == clazz ? clazz : Object.class;
        } catch (ClassNotFoundException | IllegalAccessException | LinkageError ignored) {
            return Object.class;
        }
    }

    private Access prepare(SchemaLayout layout) {
        Class<?> clazz = layout.javaClass();
        Preconditions.checkArgument(!Modifier.isAbstract(clazz.getModifiers()) && !clazz.isInterface(),
                "Class \"%s\" must be concrete.", clazz);

        try {
            MethodHandle constructor = ReflectionUtils.getConstructor(clazz);
            Preconditions.checkArgument(constructor != null, "Class \"%s\" requires an accessible no-argument constructor.", clazz);

            Class<?> receiver = receiver(clazz);
            List<Member> members = new ArrayList<>(layout.members().size());
            for (SchemaLayout.Member member : layout.members()) {
                members.add(resolveMember(layout, member, receiver));
            }

            return new Access(receiver, constructor.asType(MethodType.methodType(receiver)), List.copyOf(members));
        } catch (IllegalStateException failure) {
            throw new IllegalArgumentException("Cannot prepare fields of " + clazz.getName() + ".", failure);
        }
    }

    private Member resolveMember(SchemaLayout layout, SchemaLayout.Member member, Class<?> receiver) {
        Class<?> clazz = layout.javaClass();
        String name = member.name();
        Field field = findField(clazz, name);
        Preconditions.checkArgument(field != null, "Cannot find field \"%s.%s\".", clazz.getName(), name);

        Class<?> actual = field.getType();
        Class<?> expected = member.nested() == null
                ? member.definition().requireScalarType().clazz
                : member.nested().javaClass();

        if (actual != expected && MethodType.methodType(actual).unwrap().returnType() != expected) {
            throw new IllegalArgumentException("Field type mismatch in " + layout.name() + "." + name
                    + ": expected " + expected.getName() + ", got " + actual.getName() + ".");
        }

        VarHandle handle = ReflectionUtils.getField(field.getDeclaringClass(), name, actual);
        Preconditions.checkArgument(handle != null, "Cannot access field \"%s.%s\".", clazz.getName(), name);
        Preconditions.checkArgument(handle.coordinateTypes().size() == 1 && handle.isAccessModeSupported(VarHandle.AccessMode.SET),
                "Field \"%s.%s\" must be a mutable instance field.", clazz.getName(), name);

        Class<?> type = member.nested() == null ? expected : receiver(expected);
        MethodHandle read = handle.toMethodHandle(VarHandle.AccessMode.GET);
        MethodHandle getter = read.asType(MethodType.methodType(type, receiver));
        MethodHandle setter = handle.toMethodHandle(VarHandle.AccessMode.SET).asType(MethodType.methodType(void.class, receiver, type));
        MethodHandle reference = null;
        if (!actual.isPrimitive()) {
            reference = type.isPrimitive() ? read.asType(MethodType.methodType(actual, receiver)) : getter;
        }

        return new Member(getter, setter, reference);
    }

    @Nullable
    static Field findField(Class<?> clazz, String name) {
        for (Class<?> current = clazz; current != null; current = current.getSuperclass()) {
            Field field = ReflectionUtils.findDeclaredField(current, name);
            if (field != null) {
                return field;
            }
        }

        return null;
    }
}
