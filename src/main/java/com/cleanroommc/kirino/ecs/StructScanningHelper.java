package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.component.scan.CleanStructSignature;
import com.cleanroommc.kirino.ecs.api.component.scan.event.StructScanningEvent;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import io.github.classgraph.ClassInfo;
import io.github.classgraph.FieldInfo;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;

import java.lang.invoke.MethodHandle;
import java.util.*;

/**
 * Scan struct classes and generate a list of register plans.
 * There is no class loading involved at all.
 *
 * @see com.cleanroommc.kirino.ecs.api.CleanECSRuntime
 */
final class StructScanningHelper {

    private StructScanningHelper() {
        super();
    }

    private static List<StructRegisterPlan> generatePlans(
            Map<String, List<FieldInfo>> structs,
            FieldRegistry fieldRegistry) {

        List<StructRegisterPlan> plans = new ArrayList<>();

        Object2IntOpenHashMap<String> structNameDuplicates = new Object2IntOpenHashMap<>();
        Map<String, String> structNames = new Object2ObjectOpenHashMap<>();

        for (Map.Entry<String, List<FieldInfo>> entry : structs.entrySet()) {
            String structName = ClassScanUtils.getClassSimpleName(entry.getKey());
            int duplicate = 0;
            if (structNameDuplicates.containsKey(structName)) {
                duplicate = structNameDuplicates.getInt(structName);
                structNameDuplicates.put(structName, duplicate + 1);
            } else {
                structNameDuplicates.put(structName, 1);
            }

            if (duplicate > 0) {
                structName = structName + "$" + duplicate;
            }

            structNames.put(entry.getKey(), structName);
        }

        for (Map.Entry<String, List<FieldInfo>> entry : structs.entrySet()) {
            String structClass = entry.getKey();
            String structName = Preconditions.checkNotNull(structNames.get(structClass));
            MemberLayout memberLayout = new MemberLayout(entry.getValue().stream().map(FieldInfo::getName).toList());
            List<FieldDef> fieldDefs = new ArrayList<>();
            for (FieldInfo field : entry.getValue()) {
                String fieldClassName = field.getTypeDescriptor().toString();
                if (structNames.containsKey(fieldClassName)) {
                    fieldDefs.add(new FieldDef(structNames.get(fieldClassName)));
                } else {
                    String fieldType = Preconditions.checkNotNull(
                            fieldRegistry.getFieldTypeNameByClassName(fieldClassName));
                    fieldDefs.add(Preconditions.checkNotNull(fieldRegistry.getFieldDef(fieldType)));
                }
            }

            StructDef structDef = new StructDef(fieldDefs);

            plans.add(new StructRegisterPlan(structName, structClass, memberLayout, structDef));
        }

        return plans;
    }

    /**
     * Retrieve a list of struct register plans.
     *
     * @param event The struct scanning event
     * @param fieldRegistry The field registry
     * @return A list of struct register plans
     */
    static List<StructRegisterPlan> scanStructClasses(
            StructScanningEvent event,
            FieldRegistry fieldRegistry) {

        Preconditions.checkNotNull(event);
        Preconditions.checkNotNull(fieldRegistry);

        List<String> scanPackageNames = MethodHolder.getScanPackageNames(event);
        return ClassScanUtils.scan(scanPackageNames, CleanStructSignature.class.getName(), classes -> {
            Map<String, List<FieldInfo>> structs = new TreeMap<>();
            for (ClassInfo owner : classes.values()) {
                structs.put(owner.getName(), ClassScanUtils.getValidFields(owner, fieldRegistry, classes.keySet()));
            }

            return generatePlans(structs, fieldRegistry);
        });
    }

    private static final class MethodHolder {

        private static final Delegate DELEGATE;

        static {
            DELEGATE = new Delegate(Preconditions.checkNotNull(
                    ReflectionUtils.getFieldGetter(StructScanningEvent.class, "scanPackageNames", List.class)));
        }

        @SuppressWarnings("unchecked")
        private static List<String> getScanPackageNames(StructScanningEvent event) {
            try {
                return (List<String>) DELEGATE.scanPackageNamesGetter.invokeExact(event);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }

        private record Delegate(MethodHandle scanPackageNamesGetter) {
        }
    }
}
