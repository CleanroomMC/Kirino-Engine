package com.cleanroommc.kirino.schemata.pool;

import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.locks.ReentrantLock;

/**
 * <p>This fixed size object pool is designed for short-term high-frequency allocation and recycling to reduce GC pressure.
 * For example, it's useful for excessive amount of draw command objects per frame.</p>
 * <p>The generation mechanism is a defensive safety guard to prevent cross generation references.
 * Old-generation objects won't be borrowed again and will be abandoned. Every object from this pool is guaranteed to be uncontaminated.</p>
 * <p>Moreover, all unrecycled objects will be abandoned in the next generation, preventing dead pool.</p>
 * <p><b>Usage: per-frame-object allocation, etc.</b></p>
 */
public abstract class ThreadSafeGenPool<T> {

    private final T[] slots;
    private final Handle<T>[] handles;
    private final ReentrantLock lock = new ReentrantLock();

    // indices[0..free) are available. Each outstanding handle points back into the remaining suffix.
    private final int[] indices;
    private int free;

    @SuppressWarnings("unchecked")
    public ThreadSafeGenPool(int capacity) {
        Preconditions.checkArgument(capacity >= 0, "Pool capacity must be non-negative.");

        slots = (T[]) new Object[capacity];
        handles = (Handle<T>[]) new Handle[capacity];
        indices = new int[capacity];
        for (int i = 0; i < capacity; i++) {
            indices[i] = i;
            replace(i);
        }
        free = capacity;
    }

    private void replace(int index) {
        var handle = new Handle<>(this, index);
        T object = newObject(handle);
        handles[index] = handle;
        slots[index] = object;
    }

    public int capacity() {
        return slots.length;
    }

    public int remainingFree() {
        lock.lock();
        try {
            return free;
        } finally {
            lock.unlock();
        }
    }

    public void nextGen() {
        lock.lock();
        try {
            while (free < indices.length) {
                replace(indices[free]);
                free++;
            }
        } finally {
            lock.unlock();
        }
    }

    @NonNull
    public T lend() {
        lock.lock();
        try {
            if (free > 0) {
                int index = indices[--free];
                handles[index].position = free;
                return slots[index];
            }
        } finally {
            lock.unlock();
        }
        return newObject(new Handle<>(null, -1));
    }

    @NonNull
    public abstract T newObject(@NonNull Handle<T> handle);

    public static class Handle<T> {

        private final @Nullable ThreadSafeGenPool<T> pool;
        private final int index;
        private int position = -1;

        public Handle(@Nullable ThreadSafeGenPool<T> pool, int index) {
            this.pool = pool;
            this.index = index;
        }

        public void recycle() {
            if (pool == null) {
                return;
            }

            pool.lock.lock();
            try {
                if (position < 0 || pool.handles[index] != this) {
                    return;
                }

                int first = pool.indices[pool.free];
                pool.indices[position] = first;
                pool.handles[first].position = position;
                pool.indices[pool.free++] = index;
                position = -1;
            } finally {
                pool.lock.unlock();
            }
        }

        public boolean isInPool() {
            return pool != null && index != -1;
        }
    }
}
