package com.cleanroommc.kirino.gl.framebuffer;

import com.cleanroommc.kirino.gl.framebuffer.meta.AttachmentKind;

public interface FramebufferAttachment {

    /**
     * Attaches to the currently bound framebuffer using the target-bound path.
     */
    void attach();

    /**
     * Attaches directly to the named framebuffer using the DSA path.
     */
    void attach(int fboID);

    /**
     * @return Returns {@link AttachmentKind#COLOR} or {@link AttachmentKind#DEPTH}.
     */
    AttachmentKind kind();

    /**
     * Resizes the backing storage.
     *
     * <p>Note: The target-bound path binds zero to the texture or renderbuffer target after resize.
     * Callers that need the previous binding must track and restore it themselves.</p>
     *
     * @param fboID This is only needed for the DSA path
     */
    void resize(int width, int height, int fboID);
}
