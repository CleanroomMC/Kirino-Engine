package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Controls admission and draining under the manager monitor.
 *
 * <p>A lease begins before work preparation and retires after preparation and any
 * followed work have finished. Drain completion is published outside the manager
 * monitor so synchronous observer actions run outside that lock.</p>
 */
final class RuntimeLifecycle {

    private static final ThreadLocal<@Nullable Lease> CURRENT = new ThreadLocal<>();
    private static final ThreadLocal<@Nullable List<Lease>> ANCESTORS = new ThreadLocal<>();
    private final EntityManager manager;

    /**
     * Keep retired leases visible until their results have been published.
     * A flow can finish inside a job's completion before the job's public handle is ready.
     */
    private final List<Lease> active = new ObjectArrayList<>();
    private CleanECSRuntime.State state = CleanECSRuntime.State.RUNNING;

    /**
     * Generation checked by bound flows. A successful reset advances it without wrapping.
     */
    private long epoch;
    private @Nullable Stop stop;
    private Runnable clearScratch = () -> {
    };

    RuntimeLifecycle(EntityManager manager) {
        this.manager = manager;
    }

    void setClearScratch(Runnable action) {
        synchronized (manager) {
            clearScratch = action;
        }
    }

    long epoch() {
        synchronized (manager) {
            return epoch;
        }
    }

    CleanECSRuntime.State state() {
        synchronized (manager) {
            return state;
        }
    }

    /**
     * Checks that admission remains open. The caller must hold the manager monitor.
     *
     * @throws IllegalStateException If the runtime is stopping or closed
     */
    void requireRunning() {
        Preconditions.checkState(state == CleanECSRuntime.State.RUNNING, "The ECS runtime is not running.");
    }

    /**
     * Admits work under the manager monitor before user preparation runs.
     *
     * @param expectedEpoch Runtime epoch captured by the caller
     * @return The lease for the accepted work
     * @throws IllegalStateException If admission is closed or the epoch expired
     */
    Lease acquire(long expectedEpoch) {
        synchronized (manager) {
            manager.requireNoReentry();
            requireRunning();
            Preconditions.checkState(expectedEpoch == epoch, "This execution belongs to an expired runtime epoch.");

            Lease lease = new Lease();
            active.add(lease);
            return lease;
        }
    }

    void checkEpoch(long expectedEpoch) {
        synchronized (manager) {
            requireRunning();
            Preconditions.checkState(expectedEpoch == epoch, "This execution belongs to an expired runtime epoch.");
        }
    }

    CompletableFuture<@Nullable Void> quiesce() {
        return new ObservedCompletion(beginStop().completion);
    }

    private Stop beginStop() {
        synchronized (manager) {
            manager.requireNoReentry();
            if (stop == null) {
                stop = new Stop(active);
                state = stop.remaining == 0 ? CleanECSRuntime.State.QUIESCENT : CleanECSRuntime.State.QUIESCING;
            }

            return stop;
        }
    }

    /**
     * Drains accepted work, then cleans up on the caller's thread.
     *
     * @param reset Whether successful cleanup should reopen the runtime in a new epoch
     * @throws IllegalStateException If the caller would wait on its own execution or the runtime cannot transition
     * @throws RuntimeException If draining or cleanup fails
     */
    void finish(boolean reset) {
        Lease current = CURRENT.get();
        Preconditions.checkState(current == null || current.owner() != this,
                "Cannot wait for runtime shutdown from its own execution.");

        List<Lease> ancestors = ANCESTORS.get();
        if (ancestors != null) {
            for (Lease ancestor : ancestors) {
                Preconditions.checkState(ancestor.owner() != this,
                        "Cannot wait for runtime shutdown from a nested execution.");
            }
        }

        Stop expected = beginStop();
        expected.drained.handle((unused, failure) -> null).join();
        Throwable failure;
        synchronized (manager) {
            manager.requireNoReentry();
            Preconditions.checkState(stop == expected, "The runtime lifecycle changed while waiting for shutdown.");

            if (!expected.cleaned) {
                boolean canReset = reset && epoch != Long.MAX_VALUE;
                Throwable cleanupFailure = manager.clearEntities(canReset);
                if (reset && !canReset) {
                    cleanupFailure = ExecutionFailures.merge(cleanupFailure,
                            new IllegalStateException("The runtime epoch is exhausted."));
                }

                try {
                    clearScratch.run();
                } catch (Throwable scratchFailure) {
                    cleanupFailure = ExecutionFailures.merge(cleanupFailure, scratchFailure);
                }

                expected.failure = ExecutionFailures.merge(expected.failure, cleanupFailure);
                expected.cleaned = true;
                active.clear();
                state = CleanECSRuntime.State.CLOSED;
                if (canReset && cleanupFailure == null) {
                    epoch++;
                    stop = null;
                    state = CleanECSRuntime.State.RUNNING;
                } else {
                    manager.discardStorage();
                }
            } else {
                Preconditions.checkState(!reset, "A closed runtime cannot be reset.");
            }

            failure = expected.failure;
        }

        if (failure != null) {
            ExecutionFailures.rethrow(failure);
        }
    }

    private static void publish(CompletableFuture<@Nullable Void> future, @Nullable Throwable failure) {
        if (failure == null) {
            future.complete(null);
        } else {
            future.completeExceptionally(failure);
        }
    }

    /**
     * Tracks preparation and actual completion for one accepted job or flow.
     */
    final class Lease {

        final CompletableFuture<@Nullable Void> completion = new CompletableFuture<>();
        final ObservedCompletion observer = new ObservedCompletion(completion);
        private boolean prepared;
        private boolean finished;
        private boolean followed;
        private boolean retired;
        private @Nullable Throwable failure;

        private RuntimeLifecycle owner() {
            return RuntimeLifecycle.this;
        }

        @Nullable
        Lease enter() {
            Lease previous = CURRENT.get();
            if (previous != null) {
                List<Lease> ancestors = ANCESTORS.get();
                if (ancestors == null) {
                    ancestors = new ArrayList<>();
                    ANCESTORS.set(ancestors);
                }

                ancestors.add(previous);
            }

            CURRENT.set(this);
            return previous;
        }

        void leave(@Nullable Lease previous) {
            if (previous != null) {
                List<Lease> ancestors = Preconditions.checkNotNull(ANCESTORS.get());
                ancestors.removeLast();
                if (ancestors.isEmpty()) {
                    ANCESTORS.set(null);
                }
            }

            CURRENT.set(previous);
        }

        void run(Runnable action) {
            Lease previous = enter();
            try {
                action.run();
            } finally {
                leave(previous);
            }
        }

        void follow(CompletableFuture<@Nullable Void> actual) {
            synchronized (manager) {
                followed = true;
            }

            actual.whenComplete((unused, error) -> {
                synchronized (manager) {
                    failure = ExecutionFailures.merge(failure, error);
                    finished = true;
                }

                retireIfReady();
            });
        }

        void prepared(@Nullable Throwable error) {
            synchronized (manager) {
                prepared = true;
                failure = ExecutionFailures.merge(failure, error);
                if (!followed) {
                    finished = true;
                }
            }

            retireIfReady();
        }

        private void retireIfReady() {
            Stop completed = null;
            synchronized (manager) {
                if (!prepared || !finished || retired) {
                    return;
                }

                retired = true;
                if (stop != null) {
                    stop.failure = ExecutionFailures.mergeEnclosing(stop.failure, failure);
                    if (--stop.remaining == 0) {
                        state = CleanECSRuntime.State.QUIESCENT;
                        completed = stop;
                    }
                }
            }

            if (completed != null) {
                publish(completed.drained, completed.failure);
            }

            publish(completion, failure);
            synchronized (manager) {
                active.remove(this);
            }
        }
    }

    private static final class Stop {

        private final CompletableFuture<@Nullable Void> drained;
        private final CompletableFuture<@Nullable Void> completion;
        private int remaining;
        private @Nullable Throwable failure;
        private boolean cleaned;

        /**
         * Close and reset wait only for actual work. Quiesce observers may join the job
         * and flow handles, so publish their results first and ignore observer cancellation.
         */
        private Stop(List<Lease> active) {
            if (active.isEmpty()) {
                drained = CompletableFuture.completedFuture(null);
                completion = drained;
                return;
            }

            CompletableFuture<?>[] observers = new CompletableFuture<?>[active.size()];
            for (int i = 0; i < observers.length; i++) {
                Lease lease = active.get(i);
                observers[i] = lease.observer;
                if (!lease.retired) {
                    remaining++;
                }
            }

            drained = remaining == 0 ? CompletableFuture.completedFuture(null) : new CompletableFuture<>();
            completion = new CompletableFuture<>();
            drained.whenComplete((unused, drainFailure) ->
                    CompletableFuture.allOf(observers).whenComplete((ignored, observerFailure) ->
                            publish(completion, drainFailure)));
        }
    }
}
