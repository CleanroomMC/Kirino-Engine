package com.cleanroommc.kirino.ecs;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

final class FieldDef {

    final FieldKind fieldKind;
    final @Nullable ScalarType scalarType;
    final @Nullable String structTypeName;

    FieldDef(ScalarType scalarType) {
        Preconditions.checkNotNull(scalarType);

        fieldKind = FieldKind.SCALAR;
        this.scalarType = scalarType;
        structTypeName = null;
    }

    FieldDef(String structTypeName) {
        Preconditions.checkNotNull(structTypeName);

        fieldKind = FieldKind.STRUCT;
        scalarType = null;
        this.structTypeName = structTypeName;
    }

    ScalarType requireScalarType() {
        return Preconditions.checkNotNull(scalarType);
    }

    String requireStructTypeName() {
        return Preconditions.checkNotNull(structTypeName);
    }

    String toString(StructRegistry structRegistry) {
        Preconditions.checkNotNull(structRegistry);

        switch (fieldKind) {
            case SCALAR -> {
                return "FieldDef{ scalarType=" + scalarType + " }";
            }
            case STRUCT -> {
                StructDef structDef = structRegistry.getStructDef(requireStructTypeName());
                Preconditions.checkState(structDef != null, "Struct type \"%s\" doesn't exist.", structTypeName);

                return "FieldDef{ structType=(" + structTypeName + ")" + structDef.toString(structRegistry) + " }";
            }
            default -> {
                return "";
            }
        }
    }

    @Override
    public int hashCode() {
        int hash = 31 + fieldKind.hashCode();
        hash = 31 * hash + (scalarType == null ? 0 : scalarType.hashCode());
        return 31 * hash + (structTypeName == null ? 0 : structTypeName.hashCode());
    }
}
