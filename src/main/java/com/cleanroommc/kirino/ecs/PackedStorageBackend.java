package com.cleanroommc.kirino.ecs;

import java.lang.classfile.CodeBuilder;
import java.lang.constant.ClassDesc;

/**
 * A codec and its bindings must use the same backend for every packed group.
 */
interface PackedStorageBackend {

    PackedDataPool createPool(PackedLayout layout, int capacity);

    ClassDesc storageType();

    void emitGroupArguments(CodeBuilder code, int slot);

    void emitLoad(CodeBuilder code, FlattenedScalarType type);

    void emitStore(CodeBuilder code, FlattenedScalarType type);
}
