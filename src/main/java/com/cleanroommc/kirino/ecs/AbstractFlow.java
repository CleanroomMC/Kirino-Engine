package com.cleanroommc.kirino.ecs;

import com.cleanroommc.kirino.ecs.api.EntityManager;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.system.CleanSystem;
import com.cleanroommc.kirino.ecs.api.system.exegraph.SystemExeFlowGraph;
import com.google.common.base.Preconditions;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Executes a topology snapshot bound to the runtime epoch at construction.
 *
 * <p>A run visits barriers in topological order and waits for incoming work. It holds
 * acquired systems until draining and terminal callbacks finish. Catching {@link Throwable}
 * at the run boundary covers user code and executor failures so acquired systems are
 * released and faults reach the caller or observer.</p>
 */
abstract class AbstractFlow implements SystemExeFlowGraph {

    static final class BarrierNode {

        final String id;
        final List<Transition> outgoing = new ObjectArrayList<>();
        final List<Transition> incoming = new ObjectArrayList<>();
        @Nullable Runnable callback;
        int inDegree;

        BarrierNode(String id, @Nullable Runnable callback) {
            this.id = id;
            this.callback = callback;
        }
    }

    static final class Transition {

        final @Nullable CleanSystem system;
        final @Nullable SystemExecution execution;
        final BarrierNode from;
        final BarrierNode to;

        Transition(
                @Nullable CleanSystem system,
                @Nullable SystemExecution execution,
                BarrierNode from,
                BarrierNode to) {

            this.system = system;
            this.execution = execution;
            this.from = from;
            this.to = to;
        }
    }

    private final @Nullable Runnable finishCallback;
    private final @Nullable Consumer<Throwable> failureCallback;
    private final EntityManager entityManager;
    private final JobScheduler jobScheduler;
    private final List<BarrierNode> topo;
    private final @Nullable RuntimeLifecycle lifecycle;
    private final long epoch;
    private final AtomicBoolean executing = new AtomicBoolean();

    AbstractFlow(
            EntityManager entityManager,
            JobScheduler jobScheduler,
            List<BarrierNode> topo,
            @Nullable Runnable finishCallback,
            @Nullable Consumer<Throwable> failureCallback) {

        this.finishCallback = finishCallback;
        this.failureCallback = failureCallback;
        this.entityManager = entityManager;
        this.jobScheduler = jobScheduler;
        lifecycle = entityManager instanceof com.cleanroommc.kirino.ecs.EntityManager owned ? owned.lifecycle : null;
        epoch = lifecycle == null ? 0 : lifecycle.epoch();
        Map<BarrierNode, BarrierNode> copies = new Reference2ObjectOpenHashMap<>();
        List<BarrierNode> snapshot = new ObjectArrayList<>(topo.size());
        for (BarrierNode node : topo) {
            BarrierNode copy = new BarrierNode(node.id, node.callback);
            copies.put(node, copy);
            snapshot.add(copy);
        }

        for (BarrierNode node : topo) {
            for (Transition edge : node.outgoing) {
                BarrierNode from = Preconditions.checkNotNull(copies.get(edge.from));
                BarrierNode to = Preconditions.checkNotNull(copies.get(edge.to));
                Transition copy = new Transition(edge.system, edge.execution, from, to);
                from.outgoing.add(copy);
                to.incoming.add(copy);
            }
        }

        this.topo = snapshot;
    }

    @Override
    public void execute() {
        Run run = start();
        Throwable failure = null;
        try {
            for (BarrierNode node : topo) {
                run.dependencies(node).join();
                run.visit(node);
            }
        } catch (Throwable executionFailure) {
            failure = ExecutionFailures.unwrap(executionFailure);
        }

        run.drain().handle((unused, drainFailure) -> null).join();
        run.complete(failure);
        try {
            run.completion.join();
        } catch (Throwable completionFailure) {
            ExecutionFailures.rethrow(Preconditions.checkNotNull(ExecutionFailures.unwrap(completionFailure)));
        }
    }

    @Override
    public CompletableFuture<@Nullable Void> executeAsync(Executor executor) {
        Preconditions.checkNotNull(executor);

        Run run = start();
        try {
            executor.execute(() -> run.executeAsync(executor));
        } catch (Throwable submissionFailure) {
            executing.set(false);
            run.completion.completeExceptionally(submissionFailure);
            if (run.lease != null) {
                run.lease.prepared(null);
            }

            ExecutionFailures.rethrow(submissionFailure);
        }

        return run.lease == null ? new ObservedCompletion(run.completion) : run.lease.observer;
    }

    /**
     * Claims the flow for a new run.
     *
     * @return The accepted run in the flow's original runtime epoch
     * @throws IllegalStateException If another run is active or the epoch is unavailable
     */
    private Run start() {
        Preconditions.checkState(executing.compareAndSet(false, true),
                "Must not execute while the previous flow execution is in progress.");

        try {
            return new Run();
        } catch (Throwable failure) {
            executing.set(false);
            throw failure;
        }
    }

    @Override
    public boolean isExecuting() {
        return executing.get();
    }

    private final class Run {

        private final Map<CleanSystem, SystemExecution> systems = new Reference2ObjectOpenHashMap<>();
        private final List<SystemExecution> acquired = new ObjectArrayList<>();
        private final CompletableFuture<@Nullable Void> completion = new CompletableFuture<>();
        private final RuntimeLifecycle.@Nullable Lease lease;

        private Run() {
            lease = lifecycle == null ? null : lifecycle.acquire(epoch);
            if (lease != null) {
                lease.follow(completion);
            }
        }

        private CompletableFuture<?> dependencies(BarrierNode node) {
            List<CompletableFuture<?>> pending = new ObjectArrayList<>();
            for (Transition edge : node.incoming) {
                if (edge.system != null) {
                    SystemExecution execution = systems.get(edge.system);
                    Preconditions.checkState(execution != null, "The incoming system has not been started.");

                    pending.add(execution.completion());
                }
            }

            return CompletableFuture.allOf(pending.toArray(CompletableFuture[]::new));
        }

        private void visit(BarrierNode node) {
            if (lifecycle != null) {
                lifecycle.checkEpoch(epoch);
            }

            if (lease == null) {
                visitOwned(node);
            } else {
                lease.run(() -> visitOwned(node));
            }
        }

        private void visitOwned(BarrierNode node) {
            if (node.callback != null) {
                node.callback.run();
            }

            for (Transition edge : node.outgoing) {
                if (edge.system != null) {
                    SystemExecution execution = Preconditions.checkNotNull(edge.execution);
                    execution.acquire();
                    acquired.add(execution);
                    systems.put(edge.system, execution);
                    execution.update(edge.system, entityManager, jobScheduler);
                }
            }
        }

        private CompletableFuture<?> drain() {
            CompletableFuture<?>[] pending = new CompletableFuture<?>[acquired.size()];
            for (int i = 0; i < pending.length; i++) {
                pending[i] = acquired.get(i).completion();
            }

            return CompletableFuture.allOf(pending);
        }

        private void executeAsync(Executor executor) {
            try {
                CompletableFuture<?> pipeline = CompletableFuture.completedFuture(null);
                for (BarrierNode node : topo) {
                    pipeline = pipeline.thenCompose(unused -> dependencies(node))
                            .thenRunAsync(() -> visit(node), executor);
                }

                pipeline.whenComplete((unused, failure) -> finishAsync(failure));
            } catch (Throwable failure) {
                finishAsync(failure);
            }
        }

        private void finishAsync(@Nullable Throwable failure) {
            drain().whenComplete((unused, drainFailure) ->
                    complete(ExecutionFailures.unwrap(failure)));
        }

        private void complete(@Nullable Throwable failure) {
            if (lease == null) {
                completeOwned(failure);
            } else {
                lease.run(() -> completeOwned(failure));
                lease.prepared(null);
            }
        }

        /**
         * Reports the terminal result, releases systems, and publishes completion.
         *
         * @param failure Primary graph failure, or null if the graph reached its end
         */
        private void completeOwned(@Nullable Throwable failure) {
            for (SystemExecution execution : acquired) {
                try {
                    execution.completion().join();
                } catch (Throwable taskFailure) {
                    failure = ExecutionFailures.merge(failure, taskFailure);
                }
            }

            if (failure == null && lifecycle != null) {
                try {
                    lifecycle.checkEpoch(epoch);
                } catch (Throwable stoppingFailure) {
                    failure = stoppingFailure;
                }
            }

            if (failure == null && finishCallback != null) {
                try {
                    finishCallback.run();
                } catch (Throwable callbackFailure) {
                    failure = callbackFailure;
                }
            }

            if (failure != null && failureCallback != null) {
                try {
                    failureCallback.accept(failure);
                } catch (Throwable callbackFailure) {
                    failure = ExecutionFailures.merge(failure, callbackFailure);
                }
            }

            for (SystemExecution execution : acquired) {
                try {
                    execution.release();
                } catch (Throwable releaseFailure) {
                    failure = ExecutionFailures.merge(failure, releaseFailure);
                }
            }

            executing.set(false);
            if (failure == null) {
                completion.complete(null);
            } else {
                completion.completeExceptionally(failure);
            }
        }
    }
}
