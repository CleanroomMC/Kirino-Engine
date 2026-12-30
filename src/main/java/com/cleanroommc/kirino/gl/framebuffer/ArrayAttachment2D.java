package com.cleanroommc.kirino.gl.framebuffer;

import com.cleanroommc.kirino.gl.framebuffer.meta.AttachmentKind;
import com.cleanroommc.kirino.gl.texture.accessor.Texture2DArrayAccessor;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL45;

import java.util.function.BiFunction;

public class ArrayAttachment2D implements FramebufferAttachment {

    public final int attachmentPoint;
    public Texture2DArrayAccessor texture2DArray;
    public final @Nullable BiFunction<Integer, Integer, Texture2DArrayAccessor> texture2DArrayFactory;
    public final boolean dsa;
    private int layer = -1;

    /**
     * Target-bound mode. {@link #resize(int, int, int)} will be performed via the target-bound mode.
     *
     * <p>Note: The texture accessor must be non-DSA.</p>
     */
    public ArrayAttachment2D(int attachmentPoint, @NonNull Texture2DArrayAccessor texture2DArray) {
        Preconditions.checkArgument(attachmentPoint == GL30.GL_DEPTH_ATTACHMENT || attachmentPoint >= GL30.GL_COLOR_ATTACHMENT0 && attachmentPoint < GL30.GL_COLOR_ATTACHMENT0 + 32);
        Preconditions.checkNotNull(texture2DArray);
        Preconditions.checkState(!texture2DArray.isDsaOn());

        this.attachmentPoint = attachmentPoint;
        this.texture2DArray = texture2DArray;
        texture2DArrayFactory = null;
        dsa = false;
    }

    /**
     * DSA mode. {@link #resize(int, int, int)} will be performed via the DSA mode.
     *
     * <p>Note: The initial texture accessor must be DSA.</p>
     * <p>Note: <code>texture2DArrayFactory</code> must be a DSA texture factory
     * (Texture ID: DSA-created or bound once; Texture Accessor: DSA).</p>
     *
     * @param texture2DArrayFactory Input: width, height; Output: allocated DSA texture
     */
    public ArrayAttachment2D(
            int attachmentPoint,
            @NonNull Texture2DArrayAccessor initialTexture2DArray,
            @NonNull BiFunction<Integer, Integer, Texture2DArrayAccessor> texture2DArrayFactory) {

        Preconditions.checkArgument(attachmentPoint == GL30.GL_DEPTH_ATTACHMENT || attachmentPoint >= GL30.GL_COLOR_ATTACHMENT0 && attachmentPoint < GL30.GL_COLOR_ATTACHMENT0 + 32);
        Preconditions.checkNotNull(initialTexture2DArray);
        Preconditions.checkState(initialTexture2DArray.isDsaOn());
        Preconditions.checkNotNull(texture2DArrayFactory);

        this.attachmentPoint = attachmentPoint;
        texture2DArray = initialTexture2DArray;
        this.texture2DArrayFactory = texture2DArrayFactory;
        dsa = true;
    }

    @Override
    public void attach() {
        if (layer < 0) {
            GL32.glFramebufferTexture(GL30.GL_FRAMEBUFFER, attachmentPoint, texture2DArray.textureID(), 0);
        } else {
            GL30.glFramebufferTextureLayer(GL30.GL_FRAMEBUFFER, attachmentPoint, texture2DArray.textureID(), 0, layer);
        }
    }

    @Override
    public void attach(int fboID) {
        if (layer < 0) {
            GL45.glNamedFramebufferTexture(fboID, attachmentPoint, texture2DArray.textureID(), 0);
        } else {
            GL45.glNamedFramebufferTextureLayer(fboID, attachmentPoint, texture2DArray.textureID(), 0, layer);
        }
    }

    @Override
    public AttachmentKind kind() {
        return attachmentPoint == GL30.GL_DEPTH_ATTACHMENT ? AttachmentKind.DEPTH : AttachmentKind.COLOR;
    }

    public void selectLayer(int layer) {
        selectLayer(0, layer);
    }

    public void selectLayer(int fboID, int layer) {
        Preconditions.checkElementIndex(layer, texture2DArray.texture.layers());

        if (this.layer != layer) {
            this.layer = layer;
            reattach(fboID);
        }
    }

    private void reattach(int fboID) {
        if (dsa && fboID != 0) {
            attach(fboID);
        } else {
            attach();
        }
    }

    @Override
    public void resize(int width, int height, int fboID) {
        if (dsa) {
            Preconditions.checkNotNull(texture2DArrayFactory);
            Texture2DArrayAccessor newTexture2DArray = Preconditions.checkNotNull(texture2DArrayFactory.apply(width, height));
            Preconditions.checkState(newTexture2DArray.isDsaOn());
            Preconditions.checkState(newTexture2DArray.texture.layers() == texture2DArray.texture.layers());

            Texture2DArrayAccessor oldTexture2DArray = texture2DArray;
            texture2DArray = newTexture2DArray;

            reattach(fboID);

            oldTexture2DArray.texture.disposeManually();
        } else {
            texture2DArray.bind();
            texture2DArray.highlevel().resizeAndAllocEmpty(width, height, texture2DArray.texture.layers());
            texture2DArray.bind(0);
        }
    }
}
