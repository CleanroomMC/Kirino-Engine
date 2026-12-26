package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.schemata.collections.ObjectArrayView;
import com.google.common.base.Preconditions;

import java.util.List;

/**
 * The opposite concept is a scalar ({@link ScalarType}).
 */
final class StructDef {

    final ObjectArrayView<FieldDef> fields;

    StructDef(List<FieldDef> fields) {
        Preconditions.checkNotNull(fields);

        for (FieldDef field : fields) {
            Preconditions.checkNotNull(field);
        }

        this.fields = ObjectArrayView.copyOf(fields, FieldDef[]::new);
    }

    StructDef(FieldDef... fields) {
        Preconditions.checkNotNull(fields);

        for (FieldDef field : fields) {
            Preconditions.checkNotNull(field);
        }

        this.fields = ObjectArrayView.copyOf(fields);
    }

    String toString(StructRegistry structRegistry) {
        Preconditions.checkNotNull(structRegistry);

        StringBuilder builder = new StringBuilder();
        builder.append("StructDef{ ");
        FieldDef[] definitions = fields.elements();
        for (int i = 0; i < definitions.length; i++) {
            FieldDef field = definitions[i];
            if (i == definitions.length - 1) {
                builder.append(field.toString(structRegistry));
            } else {
                builder.append(field.toString(structRegistry)).append(", ");
            }
        }

        builder.append(" }");
        return builder.toString();
    }
}
