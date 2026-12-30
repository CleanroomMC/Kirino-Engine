package com.cleanroommc.kirino.gl;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

public abstract class GLDisposable implements Comparable<GLDisposable> {

    @NonNull
    public final String getName() {
        return getResourceIdentifier() + "@" + this.hashCode();
    }

    /**
     * @return The name of this type of resource
     */
    @NonNull
    public String getResourceIdentifier() {
        return this.getClass().getSimpleName();
    }

    /**
     * @return Larger the number, higher the priority it gets disposed
     */
    public int disposePriority() {
        return 0;
    }

    /**
     * @implNote Implement the <code>GL delete</code> logic here
     */
    protected abstract void dispose();

    @Override
    public final int compareTo(@NonNull GLDisposable other) {
        Preconditions.checkNotNull(other);

        return -Integer.compare(this.disposePriority(), other.disposePriority());
    }

    /**
     * Deletes this object early in the scope that registered it. No further use is valid.
     */
    public final void disposeManually() {
        GLResourceManager.disposeEarly(this);
    }
}
