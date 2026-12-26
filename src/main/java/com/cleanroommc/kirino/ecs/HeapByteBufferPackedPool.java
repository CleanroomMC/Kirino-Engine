package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.GeneratedInvocation;
import com.cleanroommc.kirino.ecs.api.storage.PrimitiveArray;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.Nullable;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Objects;

/**
 * All accesses use absolute offsets to preserve the shared buffer position,
 * and only the archetype may replace the buffer between executions.
 */
final class HeapByteBufferPackedPool implements PackedDataPool {

    @GeneratedInvocation
    static HeapByteBufferPackedPool poolAt(ColumnBinding binding, int slot) {
        return (HeapByteBufferPackedPool) binding.storage[slot];
    }

    private final PackedLayout layout;
    private final int stride;
    private ByteBuffer buffer;
    private int length;

    HeapByteBufferPackedPool(PackedLayout layout, int length) {
        this.layout = layout;
        stride = layout.stride();
        buffer = allocate(length);
        this.length = length;
    }

    private ByteBuffer allocate(int length) {
        Preconditions.checkArgument(length >= 0 && length <= PoolCapacity.maxPackedRows(stride),
                "Packed group \"%s\" exceeds the buffer capacity at \"%s\" rows.", layout.group(), length);

        return ByteBuffer.allocate(length * stride).order(ByteOrder.nativeOrder());
    }

    @GeneratedInvocation
    ByteBuffer buffer() {
        return buffer;
    }

    int length() {
        return length;
    }

    @GeneratedInvocation
    int rowOffset(int row) {
        return Objects.checkIndex(row, length) * stride;
    }

    @Override
    public void bindColumns(@Nullable PrimitiveArray[] columns) {
        for (PackedLayout.Field field : layout.fields().elements()) {
            columns[field.column().ordinal()] = new HeapByteBufferColumn(field, this);
        }
    }

    @Override
    public void copyTo(int sourceRow, RowStorage destination, int targetRow) {
        HeapByteBufferPackedPool target = (HeapByteBufferPackedPool) destination;
        Preconditions.checkArgument(target.layout == layout, "Packed layouts must match.");

        int sourceOffset = rowOffset(sourceRow);
        int targetOffset = target.rowOffset(targetRow);
        target.buffer.put(targetOffset, buffer, sourceOffset, stride);
    }

    @Override
    public Object detachStorage() {
        ByteBuffer allocation = buffer;
        replaceStorage(allocate(0), 0);
        return allocation;
    }

    @Override
    public Object resizedStorage(int length) {
        ByteBuffer replacement = allocate(length);
        replacement.put(0, buffer, 0, Math.min(buffer.capacity(), replacement.capacity()));
        return replacement;
    }

    @Override
    public void replaceStorage(Object replacement, int length) {
        buffer = (ByteBuffer) replacement;
        this.length = length;
    }
}
