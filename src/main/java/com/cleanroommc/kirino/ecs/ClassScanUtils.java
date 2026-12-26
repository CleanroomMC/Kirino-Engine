package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.Packed;
import com.google.common.base.Preconditions;
import io.github.classgraph.ClassGraph;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.FieldInfo;
import io.github.classgraph.ScanResult;
import it.unimi.dsi.fastutil.objects.Object2ObjectAVLTreeMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import java.util.*;
import java.util.function.Function;

/**
 * A util class that only works for {@link ComponentScanningHelper} and {@link StructScanningHelper}
 *
 * @see ComponentScanningHelper
 * @see StructScanningHelper
 */
final class ClassScanUtils {

    private ClassScanUtils() {
    }

    static String getClassSimpleName(String className) {
        int lastDot = className.lastIndexOf('.');
        return lastDot == -1 ? className : className.substring(lastDot + 1);
    }

    static ObjectArrayList<FieldInfo> getValidFields(
            ClassInfo owner,
            FieldRegistry registry,
            Set<String> discoveredStructs) {

        ObjectArrayList<FieldInfo> fields = new ObjectArrayList<>();
        for (FieldInfo field : owner.getFieldInfo()) {
            String type = field.getTypeDescriptor().toString();
            if (discoveredStructs.contains(type) || registry.fieldTypeExistsByClassName(type)) {
                fields.add(field);
            } else {
                Preconditions.checkArgument(!field.hasAnnotation(Packed.class.getName()),
                        "Unregistered type \"%s\" for @Packed field \"%s.%s\".", type, owner.getName(), field.getName());
            }
        }

        fields.sort(Comparator.comparing(FieldInfo::getName));

        return fields;
    }

    /**
     * Build plans while annotation metadata is live. ClassGraph objects must not escape the scan.
     */
    static <T> List<T> scan(
            List<String> packages,
            String annotation,
            Function<Map<String, ClassInfo>, List<T>> buildPlans) {

        if (packages.isEmpty()) {
            return List.of();
        }

        try (ScanResult scanResult = new ClassGraph()
                .enableAllInfo()
                .acceptPackages(packages.toArray(new String[0]))
                .scan()) {
            Map<String, ClassInfo> allClassInfos = new Object2ObjectAVLTreeMap<>();
            for (ClassInfo classInfo : scanResult.getClassesWithAnnotation(annotation)) {
                allClassInfos.put(classInfo.getName(), classInfo);
            }

            return buildPlans.apply(allClassInfos);
        }
    }
}
