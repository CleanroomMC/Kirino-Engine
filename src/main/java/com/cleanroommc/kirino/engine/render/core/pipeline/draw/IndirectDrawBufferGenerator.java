package com.cleanroommc.kirino.engine.render.core.pipeline.draw;

import com.cleanroommc.kirino.engine.render.core.pipeline.draw.cmd.LowLevelDC;
import com.cleanroommc.kirino.gl.buffer.MappedUploadRing;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;

public final class IndirectDrawBufferGenerator implements AutoCloseable {

    public static final int IDB_STRIDE_BYTE = 5 * Integer.BYTES;

    public final int bufferSize;
    private MappedUploadRing uploads;
    private MappedUploadRing.@Nullable Slot active;
    private boolean closed;

    public IndirectDrawBufferGenerator(int bufferSize) {
        Preconditions.checkArgument(bufferSize >= IDB_STRIDE_BYTE, "Expected space for at least one indirect command.");

        this.bufferSize = bufferSize;
    }

    /**
     * Call after issuing every draw generated for this batch. The GPU may still be reading its slot.
     */
    public void reset() {
        if (active != null) {
            uploads.submit();
            active = null;
        }
    }

    @NonNull
    public LowLevelDC generate(@NonNull List<LowLevelDC> units, int vao, int mode, int elementType) {
        Preconditions.checkState(!closed, "Indirect draw generator has been closed.");
        Preconditions.checkNotNull(units);
        Preconditions.checkArgument(!units.isEmpty(), "Expected indirect draw units.");

        int offset = active == null ? 0 : active.words.position() * Integer.BYTES;
        boolean fits = units.size() <= (bufferSize - offset) / IDB_STRIDE_BYTE;
        Preconditions.checkArgument(fits, "Indirect draw batch exceeds its %s byte buffer.", bufferSize);

        for (var unit : units) {
            boolean compatible = unit.type == LowLevelDC.DrawType.MULTI_ELEMENTS_INDIRECT_UNIT && unit.vao == vao
                    && unit.mode == mode && unit.elementType == elementType;
            Preconditions.checkArgument(compatible, "All units must use the same vertex array, mode and index type.");
        }
        if (uploads == null) {
            uploads = new MappedUploadRing(4, bufferSize);
        }
        if (active == null) {
            active = uploads.acquire();
        }

        var words = active.words;
        for (var unit : units) {
            words.put(unit.idIndicesCount)
                    .put(unit.idInstanceCount)
                    .put(unit.idEboFirstIndex)
                    .put(unit.idBaseVertex)
                    .put(unit.idBaseInstance);
            unit.recycle();
        }

        return LowLevelDC.acquire().fillMultiElementIndirect(
                vao, active.id(), mode, elementType, offset, IDB_STRIDE_BYTE, units.size());
    }

    @Override
    public void close() {
        closed = true;
        active = null;
        if (uploads != null) {
            uploads.close();
            uploads = null;
        }
    }
}
