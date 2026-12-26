package com.cleanroommc.kirino.ecs.api.component;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Fields in the same group share one contiguous record per row of a component.
 * The field must have a registered scalar or struct type.
 * Group IDs are nonnegative and local to the component. The default group is 0.
 * Annotating a composite places all its leaves in that group, overriding nested annotations.
 * Leaves without a group retain independent primitive columns.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Packed {

    int group() default 0;
}
