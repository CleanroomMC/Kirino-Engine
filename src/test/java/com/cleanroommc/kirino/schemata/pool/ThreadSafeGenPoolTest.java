package com.cleanroommc.kirino.schemata.pool;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

class ThreadSafeGenPoolTest {

    private record Loan(ThreadSafeGenPool.Handle<Loan> handle) {
    }

    private static final class Pool extends ThreadSafeGenPool<Loan> {

        Pool(int capacity) {
            super(capacity);
        }

        @NonNull
        @Override
        public Loan newObject(@NonNull Handle<Loan> handle) {
            return new Loan(handle);
        }
    }

    @Test
    void testStaleLoanReturn() {
        var pool = new Pool(2);
        var first = pool.lend();
        var second = pool.lend();
        var overflow = pool.lend();
        assertFalse(overflow.handle.isInPool());
        overflow.handle.recycle();
        second.handle.recycle();
        assertEquals(1, pool.remainingFree());
        pool.nextGen();
        second.handle.recycle();
        assertEquals(2, pool.remainingFree());
        var a = pool.lend();
        var b = pool.lend();
        assertTrue(a == second || b == second);
        assertNotSame(first, a);
        assertNotSame(first, b);
        first.handle.recycle();
        assertEquals(0, pool.remainingFree());
        assertFalse(pool.lend().handle.isInPool());
    }

    @Test
    void testConcurrentRetirement() {
        var pool = new Pool(127);
        var random = new Random(345);
        var abandoned = new HashSet<Loan>();
        for (int cycle = 0; cycle < 60; cycle++) {
            var loans = new ArrayList<Loan>();
            for (int i = 0; i < pool.capacity(); i++) {
                Loan loan = pool.lend();
                assertFalse(abandoned.contains(loan));
                assertTrue(loan.handle.isInPool());
                loans.add(loan);
            }
            assertEquals(loans.size(), new HashSet<>(loans).size());
            Collections.shuffle(loans, random);
            int returned = random.nextInt(pool.capacity() + 1);
            loans.subList(0, returned).forEach(loan -> loan.handle.recycle());
            abandoned.addAll(loans.subList(returned, loans.size()));
            assertEquals(returned, pool.remainingFree());
            var duplicate = CompletableFuture.runAsync(() -> {
                for (int i = 0; i < returned; i++) {
                    loans.get(i).handle.recycle();
                }
            });
            pool.nextGen();
            duplicate.join();
            loans.forEach(loan -> loan.handle.recycle());
            assertEquals(pool.capacity(), pool.remainingFree());
        }
    }
}
