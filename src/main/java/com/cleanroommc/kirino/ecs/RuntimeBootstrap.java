package com.cleanroommc.kirino.ecs;

import com.cleanroommc.anone.reveal.ReflectiveInvocation;
import com.cleanroommc.kirino.ecs.api.CleanECSRuntime;
import com.cleanroommc.kirino.ecs.api.ECSSessionKey;
import com.cleanroommc.kirino.ecs.api.component.CleanComponent;
import com.cleanroommc.kirino.ecs.api.component.scan.event.ComponentScanningEvent;
import com.cleanroommc.kirino.ecs.api.component.scan.event.StructScanningEvent;
import com.cleanroommc.kirino.ecs.api.job.JobScheduler;
import com.cleanroommc.kirino.ecs.api.job.ParallelJob;
import com.cleanroommc.kirino.ecs.api.job.event.JobRegistrationEvent;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.google.common.base.Preconditions;
import com.google.common.base.Throwables;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * Builds the registries before publishing runtime services.
 *
 * <p>Bootstrap registers built-in scalar shapes, discovers structs, freezes struct and
 * field definitions, prepares component schemas, then resolves job bindings against
 * the locked component registry. Registration events run on the bootstrap caller's thread.</p>
 */
final class RuntimeBootstrap {

    private final StructRegistry structRegistry = new StructRegistry();
    private final FieldRegistry fieldRegistry = new FieldRegistry(structRegistry);
    private final Logger logger;
    private ComponentRegistry componentRegistry;
    private JobRegistry jobRegistry;

    private RuntimeBootstrap(Logger logger, List<String> structs) {
        this.logger = logger;
        for (ScalarType type : ScalarType.values()) {
            fieldRegistry.registerFieldType(type.name().toLowerCase(Locale.ROOT), type.clazz, new FieldDef(type));
        }

        for (StructRegisterPlan plan : StructScanningHelper.scanStructClasses(structs, fieldRegistry)) {
            // struct class loading
            Class<?> structClass;
            try {
                structClass = Class.forName(plan.structClass(), false, Thread.currentThread().getContextClassLoader());
            } catch (ClassNotFoundException e) { // impossible
                throw new RuntimeException("Unexpected class not found.", e);
            }

            try {
                structClass.getDeclaredConstructor();
            } catch (NoSuchMethodException e) {
                throw new RuntimeException(
                        "CleanStruct " + structClass.getName() + " is missing a default constructor with no parameters.", e);
            }

            structRegistry.registerStructType(
                    plan.structName(),
                    structClass,
                    plan.memberLayout(),
                    plan.structDef());
            fieldRegistry.registerFieldType(
                    plan.structName(),
                    structClass,
                    new FieldDef(plan.structName()));

            logger.debug("Registered struct \"{}\". Loaded \"{}\".", plan.structName(), plan.structClass());
        }

        structRegistry.lock();
        fieldRegistry.lock();

        logger.debug("Struct defs are as follows:{}", structRegistry.getStructDataMap().isEmpty() ? " (Empty)" : "");
        for (Map.Entry<String, StructRegistry.Data> entry : structRegistry.getStructDataMap().entrySet()) {
            logger.debug("  - {}: {}", entry.getKey(), entry.getValue().getStructDef().toString(structRegistry));
        }
    }

    private void components(List<String> packages) {
        componentRegistry = new ComponentRegistry(fieldRegistry);
        for (ComponentRegisterPlan plan : ComponentScanningHelper.scanComponentClasses(packages, fieldRegistry)) {
            // component class loading
            Class<? extends CleanComponent> componentClass;
            try {
                componentClass = Class.forName(plan.componentClass(), false, Thread.currentThread().getContextClassLoader())
                        .asSubclass(CleanComponent.class);
            } catch (ClassNotFoundException e) { // impossible
                throw new RuntimeException("Unexpected class not found.", e);
            }

            try {
                componentClass.getDeclaredConstructor();
            } catch (NoSuchMethodException e) {
                throw new RuntimeException(
                        "CleanComponent " + componentClass.getName() + " is missing a default constructor with no parameters.", e);
            }

            componentRegistry.registerComponent(
                    plan.componentName(),
                    componentClass,
                    plan.memberLayout(),
                    plan.fieldTypeNames());

            logger.debug("Registered component \"{}\". Loaded \"{}\".", plan.componentName(), plan.componentClass());
        }

        componentRegistry.lock();

        logger.debug("Component descs are as follows:{}", componentRegistry.getComponentDataMap().isEmpty() ? " (Empty)" : "");

        for (Map.Entry<String, ComponentRegistry.Data> entry : componentRegistry.getComponentDataMap().entrySet()) {
            ComponentRegistry.Data data = entry.getValue();

            logger.debug("  - {}: {}", entry.getKey(), data.componentDesc.toString(structRegistry));
            logger.debug("  - {}: {}", entry.getKey(), data.layout.columns());
        }
    }

    private void jobs(List<Class<? extends ParallelJob>> parallelJobs) {
        jobRegistry = new JobRegistry(componentRegistry);
        for (Class<? extends ParallelJob> clazz : parallelJobs) {
            jobRegistry.registerParallelJob(clazz);
            JobDefinition definition = Preconditions.checkNotNull(jobRegistry.getDefinition(clazz));
            logger.debug("Parallel job \"{}\" registered. Data queries are as follows:{}", clazz.getName(),
                    definition.dataBindings.length == 0 && definition.externalBindings.length == 0 ? " (Empty)" : "");

            List<String> arrayQueries = new ArrayList<>();
            for (JobDefinition.DataBinding binding : definition.dataBindings) {
                arrayQueries.add(componentRegistry.getComponentName(binding.component) + "; "
                        + String.join(".", binding.column.path()));
            }

            List<String> externalQueries = new ArrayList<>();
            for (JobDefinition.ExternalBinding binding : definition.externalBindings) {
                externalQueries.add(binding.key);
            }

            arrayQueries = arrayQueries.stream().sorted().toList();
            externalQueries = externalQueries.stream().sorted().toList();

            for (String query : arrayQueries) {
                logger.debug("  - Array query: {}", query);
            }

            for (String query : externalQueries) {
                logger.debug("  - External query: {}", query);
            }
        }
    }

    private CleanECSRuntime build() {
        var manager = new EntityManager(componentRegistry);
        return newRuntime(manager, new JobExecutor(jobRegistry, manager));
    }

    @ReflectiveInvocation
    static Map<ECSSessionKey, CleanECSRuntime> create(EventBus eventBus, Logger logger, Set<ECSSessionKey> keys) {
        var stages = new LinkedHashMap<ECSSessionKey, RuntimeBootstrap>();
        var structs = new StructScanningEvent(keys);
        eventBus.post(structs);
        for (var key : keys) {
            stages.put(key, new RuntimeBootstrap(logger, structs.registrations(key)));
        }

        var components = new ComponentScanningEvent(keys);
        eventBus.post(components);
        stages.forEach((key, stage) -> stage.components(components.registrations(key)));

        var jobs = new JobRegistrationEvent(keys);
        eventBus.post(jobs);
        stages.forEach((key, stage) -> stage.jobs(jobs.registrations(key)));

        var sessions = new LinkedHashMap<ECSSessionKey, CleanECSRuntime>();
        stages.forEach((key, stage) -> sessions.put(key, stage.build()));
        return Collections.unmodifiableMap(sessions);
    }

    static JobScheduler newJobScheduler(JobRegistry registry) {
        return MethodHolder.newJobScheduler(new JobExecutor(registry));
    }

    static CleanECSRuntime newRuntime(EntityManager manager, JobExecutor executor) {
        return MethodHolder.newRuntime(manager, MethodHolder.newJobScheduler(executor));
    }

    @ReflectiveInvocation
    static CleanECSRuntime newSession(com.cleanroommc.kirino.ecs.api.EntityManager manager, JobScheduler scheduler) {
        return MethodHolder.executor(scheduler).newSession((EntityManager) manager);
    }

    @ReflectiveInvocation
    static CleanECSRuntime.State state(com.cleanroommc.kirino.ecs.api.EntityManager manager) {
        return ((EntityManager) manager).lifecycle.state();
    }

    @ReflectiveInvocation
    static CompletableFuture<@Nullable Void> quiesce(com.cleanroommc.kirino.ecs.api.EntityManager manager) {
        return ((EntityManager) manager).lifecycle.quiesce();
    }

    @ReflectiveInvocation
    static void finish(com.cleanroommc.kirino.ecs.api.EntityManager manager, boolean reset) {
        ((EntityManager) manager).lifecycle.finish(reset);
    }

    private static final class MethodHolder {

        private static final Delegate DELEGATE;

        static {
            DELEGATE = new Delegate(
                    Preconditions.checkNotNull(ReflectionUtils.getConstructor(JobScheduler.class, Object.class)),
                    Preconditions.checkNotNull(ReflectionUtils.getConstructor(CleanECSRuntime.class,
                            com.cleanroommc.kirino.ecs.api.EntityManager.class, JobScheduler.class)),
                    Preconditions.checkNotNull(ReflectionUtils.getFieldGetter(JobScheduler.class, "executor", Object.class)));
        }

        private static JobScheduler newJobScheduler(Object executor) {
            try {
                return (JobScheduler) DELEGATE.schedulerConstructor.invokeExact(executor);
            } catch (Throwable failure) {
                Throwables.throwIfUnchecked(failure);
                throw new CompletionException(failure);
            }
        }

        private static JobExecutor executor(JobScheduler scheduler) {
            try {
                return (JobExecutor) (Object) DELEGATE.executorGetter.invokeExact(scheduler);
            } catch (Throwable cause) {
                Throwables.throwIfUnchecked(cause);
                throw new CompletionException(cause);
            }
        }

        private static CleanECSRuntime newRuntime(
                com.cleanroommc.kirino.ecs.api.EntityManager entities,
                JobScheduler scheduler) {

            try {
                return (CleanECSRuntime) DELEGATE.runtimeConstructor.invokeExact(entities, scheduler);
            } catch (Throwable failure) {
                Throwables.throwIfUnchecked(failure);
                throw new CompletionException(failure);
            }
        }

        private record Delegate(
                MethodHandle schedulerConstructor,
                MethodHandle runtimeConstructor,
                MethodHandle executorGetter) {
        }
    }
}
