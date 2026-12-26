package com.cleanroommc.kirino.ecs;

import java.lang.classfile.CodeBuilder;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.nio.ByteBuffer;

import static java.lang.constant.ConstantDescs.CD_byte;
import static java.lang.constant.ConstantDescs.CD_int;
import static java.lang.constant.MethodTypeDesc.of;

final class HeapByteBufferBackend implements PackedStorageBackend {

    private static ClassDesc descriptor(Class<?> type) {
        return type.describeConstable().orElseThrow();
    }

    private static final ClassDesc BINDING = descriptor(ColumnBinding.class);
    private static final ClassDesc POOL = descriptor(HeapByteBufferPackedPool.class);
    private static final ClassDesc BUFFER = descriptor(ByteBuffer.class);

    @Override
    public PackedDataPool createPool(PackedLayout layout, int capacity) {
        return new HeapByteBufferPackedPool(layout, capacity);
    }

    @Override
    public ClassDesc storageType() {
        return BUFFER;
    }

    @Override
    public void emitGroupArguments(CodeBuilder code, int slot) {
        int pool = code.allocateLocal(TypeKind.REFERENCE);
        code.aload(1).loadConstant(slot).invokestatic(POOL, "poolAt", of(POOL, BINDING, CD_int)).astore(pool);
        code.aload(0).aload(pool).invokevirtual(POOL, "buffer", of(BUFFER)).aload(pool).iload(2).invokevirtual(POOL, "rowOffset", of(CD_int, CD_int));
    }

    @Override
    public void emitLoad(CodeBuilder code, FlattenedScalarType type) {
        if (type == FlattenedScalarType.BOOL || type == FlattenedScalarType.BYTE) {
            code.invokevirtual(BUFFER, "get", of(CD_byte, CD_int));
            if (type == FlattenedScalarType.BOOL) {
                code.ifThenElse(CodeBuilder::iconst_1, CodeBuilder::iconst_0);
            }
        } else {
            code.invokevirtual(BUFFER, "get" + type.accessorSuffix, of(descriptor(type.clazz), CD_int));
        }
    }

    @Override
    public void emitStore(CodeBuilder code, FlattenedScalarType type) {
        if (type == FlattenedScalarType.BOOL || type == FlattenedScalarType.BYTE) {
            code.invokevirtual(BUFFER, "put", of(BUFFER, CD_int, CD_byte));
        } else {
            code.invokevirtual(BUFFER, "put" + type.accessorSuffix, of(BUFFER, CD_int, descriptor(type.clazz)));
        }

        code.pop();
    }
}
