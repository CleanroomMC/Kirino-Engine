package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import java.util.Map;

class LegacyAccessHandlePool {

    private final Map<Class<?>, Element> membersMap = new Reference2ObjectOpenHashMap<>();

    void register(Class<?> clazz, MemberLayout memberLayout) {
        Preconditions.checkNotNull(clazz);
        Preconditions.checkNotNull(memberLayout);

        try {

            Element element = membersMap.computeIfAbsent(clazz, (cls) -> new Element());
            element.memberLayout = memberLayout;
            element.methodHandle = ReflectionUtils.getConstructor(clazz);

            for (String fieldName: memberLayout.fieldNames) {
                VarHandle fieldHandle = ReflectionUtils.getFieldHandleByNameIncludingSuperclasses(clazz, fieldName);
                MethodHandle setterHandle = fieldHandle.toMethodHandle(VarHandle.AccessMode.SET);
                element.setters.put(fieldName, setterHandle);
                MethodHandle getterHandle = fieldHandle.toMethodHandle(VarHandle.AccessMode.GET);
                element.getters.put(fieldName, getterHandle);
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    boolean classRegistered(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        return membersMap.containsKey(clazz);
    }

    @Nullable
    Object newClass(Class<?> clazz) {
        Preconditions.checkNotNull(clazz);

        final Element element = membersMap.get(clazz);

        if (element == null) {
            return null;
        }

        MethodHandle ctor = element.methodHandle;
        if (ctor == null) {
            return null;
        }

        try {
            return ctor.invoke();
        } catch (Throwable e) {
            return null;
        }
    }

    void setFieldValue(
            Class<?> clazz,
            Object target,
            String fieldName,
            @Nullable Object value) {

        Preconditions.checkNotNull(clazz);
        Preconditions.checkNotNull(target);
        Preconditions.checkNotNull(fieldName);

        final Element element = membersMap.get(clazz);

        if (element == null) {
            return;
        }

        MethodHandle setter = element.setters.get(fieldName);
        if (setter == null) {
            return;
        }

        try {
            setter.invoke(target, value);
        } catch (Throwable ignore) {
        }
    }

    @Nullable
    Object getFieldValue(Class<?> clazz, Object target, String fieldName) {
        Preconditions.checkNotNull(clazz);
        Preconditions.checkNotNull(target);
        Preconditions.checkNotNull(fieldName);

        final Element element = membersMap.get(clazz);

        if (element == null) {
            return null;
        }

        MethodHandle getter = element.getters.get(fieldName);
        if (getter == null) {
            return null;
        }

        try {
            return getter.invoke(target);
        } catch (Throwable e) {
            return null;
        }
    }

    private static class Element {

        private @Nullable MemberLayout memberLayout;
        private @Nullable MethodHandle methodHandle;

        private final Map<String, MethodHandle> setters;
        private final Map<String, MethodHandle> getters;

        private Element() {
            setters = new Object2ObjectOpenHashMap<>();
            getters = new Object2ObjectOpenHashMap<>();
        }

        private Element(
                @Nullable MemberLayout memberLayout,
                @Nullable MethodHandle methodHandle,
                Map<String, MethodHandle> setters,
                Map<String, MethodHandle> getters) {

            this.memberLayout = memberLayout;
            this.methodHandle = methodHandle;
            this.setters = setters;
            this.getters = getters;
        }
    }
}
