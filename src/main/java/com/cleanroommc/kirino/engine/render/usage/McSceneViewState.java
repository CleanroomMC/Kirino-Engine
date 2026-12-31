package com.cleanroommc.kirino.engine.render.usage;

import com.cleanroommc.kirino.config.KirinoConfig;
import com.cleanroommc.kirino.engine.ecs.EngineECS;
import com.cleanroommc.kirino.engine.ShutdownManager;
import com.cleanroommc.kirino.engine.render.core.camera.MinecraftCamera;
import com.cleanroommc.kirino.engine.render.usage.scene.MinecraftScene;
import com.cleanroommc.kirino.engine.render.usage.terrain.TerrainScene;
import com.cleanroommc.kirino.engine.render.usage.terrain.gpu.TerrainRenderer;
import com.cleanroommc.kirino.engine.resource.ResourceLayout;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import com.cleanroommc.kirino.gl.GLFence;
import com.cleanroommc.kirino.utils.ForkJoinPoolUtils;
import com.google.common.base.Preconditions;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.LoaderState;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import org.joml.Vector3d;
import org.jspecify.annotations.NonNull;

import java.util.concurrent.ForkJoinPool;
import java.util.function.Supplier;

/**
 * @see com.cleanroommc.kirino.engine.process.graphics.install.McSceneViewStateInit
 */
public final class McSceneViewState {

    public final MinecraftCamera camera;
    private volatile MinecraftScene scene;
    private final WorldSceneLifecycle<WorldClient> lifecycle;
    public final ResourceSlot<TerrainScene> terrainScene;
    public final ResourceSlot<TerrainRenderer> terrainRenderer;
    private final Vector3d position = new Vector3d();

    public McSceneViewState(
            @NonNull ResourceStorage storage,
            @NonNull ResourceLayout resourceLayout,
            @NonNull EngineECS ecs) {

        Preconditions.checkNotNull(storage);
        Preconditions.checkNotNull(resourceLayout);
        Preconditions.checkNotNull(ecs);

        camera = new MinecraftCamera();

        ForkJoinPool systemFlowPool = ForkJoinPoolUtils.newWorkStealingPool("KirinoMinecraftSystemFlow");
        ForkJoinPool systemPool = ForkJoinPoolUtils.newWorkStealingPool("KirinoMinecraftSystem");

        Runnable workerShutdown = () -> {
            ecs.quiesceWorld().handle((unused, failure) -> null).join();
            ForkJoinPoolUtils.shutdownPool(systemFlowPool, 5);
            ForkJoinPoolUtils.shutdownPool(systemPool, 5);
        };
        ShutdownManager.registerAsync(workerShutdown);

        terrainScene = resourceLayout.slot(TerrainScene.class, "terrain_scene");
        terrainRenderer = resourceLayout.slot(TerrainRenderer.class, "terrain_renderer");
        Supplier<MinecraftScene> createScene = () -> new MinecraftScene(
                ecs,
                camera,
                () -> storage.get(terrainScene),
                systemFlowPool,
                systemPool);
        lifecycle = new WorldSceneLifecycle<>(new WorldSceneLifecycle.Backend<>() {

            private final GLFence gpuFence = new GLFence();

            @Override
            public void attach(WorldClient world) {
                if (scene == null) {
                    scene = createScene.get();
                }

                scene.tryUpdateWorld(world);
            }

            @Override
            public void detach() {
                if (scene != null) {
                    scene.detachWorld();
                }
            }

            @Override
            public java.util.concurrent.CompletableFuture<Void> quiesce() {
                return ecs.quiesceWorld();
            }

            @Override
            public void beginGpuDrain() {
                if (storage.has(terrainRenderer)) {
                    gpuFence.begin();
                }
            }

            @Override
            public boolean gpuReady() {
                return gpuFence.ready();
            }

            @Override
            public void awaitGpu() {
                gpuFence.await();
            }

            @Override
            public void reset() {
                ecs.resetWorld();
                releaseScene(false);
            }

            @Override
            public void close() {
                ecs.closeWorld();
                releaseScene(true);
            }

            private void releaseScene(boolean closing) {
                if (scene != null) {
                    scene.releaseWorldReferences();
                    scene = null;
                }

                var terrain = storage.has(terrainScene) ? storage.get(terrainScene) : null;
                var renderer = storage.has(terrainRenderer) ? storage.get(terrainRenderer) : null;
                if (closing) {
                    try (terrain) {
                        if (renderer != null) {
                            renderer.close();
                        }
                    }
                } else {
                    if (terrain != null) {
                        terrain.reset();
                    }
                    if (renderer != null) {
                        renderer.reset();
                    }
                }
            }

            @Override
            public void update() {
                scene.update();
            }
        });

        SceneMenuTicker menuTicker = new SceneMenuTicker(
                () -> Minecraft.getMinecraft().world == null,
                () -> lifecycle.update(null));

        var loader = Loader.instance();
        var previous = loader.activeModContainer();
        boolean registerAsKirino = previous == null && loader.getLoaderState() != LoaderState.NOINIT;
        if (registerAsKirino) {
            loader.setActiveModContainer(loader.getIndexedModList().get("kirino_engine"));
        }
        try {
            MinecraftForge.EVENT_BUS.register(menuTicker);
            MinecraftForge.EVENT_BUS.register(this);
        } finally {
            if (registerAsKirino) {
                loader.setActiveModContainer(previous);
            }
        }

        ShutdownManager.registerPreparation(() -> {
            lifecycle.close();
            MinecraftForge.EVENT_BUS.unregister(this);
            MinecraftForge.EVENT_BUS.unregister(menuTicker);
            ForkJoinPoolUtils.shutdownPool(systemFlowPool, 5);
            ForkJoinPoolUtils.shutdownPool(systemPool, 5);
            ShutdownManager.unregisterAsync(workerShutdown);
        });
    }

    public void updateWorld(WorldClient world) {
        lifecycle.update(world);
    }

    public void finishTerrain() {
        if (scene != null) {
            scene.finishTerrain();
        }
    }

    public void notifyBlockUpdate(int x, int y, int z, IBlockState previous, IBlockState next) {
        MinecraftScene current = scene;
        if (current != null) {
            current.invalidate(x, y, z);
        }
    }

    public void notifyLightUpdate(int x, int y, int z) {
        MinecraftScene current = scene;
        if (current != null) {
            current.invalidateLight(x, y, z);
        }
    }

    @SubscribeEvent
    public void onTextureStitch(TextureStitchEvent.@NonNull Post event) {
        MinecraftScene current = scene;
        if (current != null && event.getMap() == Minecraft.getMinecraft().getTextureMapBlocks()) {
            current.reloadMaterials();
        }
    }

    public void prepareTerrain(@NonNull TerrainRenderer renderer, int width, int height) {
        Preconditions.checkNotNull(renderer);

        MinecraftScene current = scene;
        if (current == null || !current.isTerrainReady()) {
            renderer.skip();
            return;
        }

        var environment = current.environment.capture(Minecraft.getMinecraft(), (float) camera.getPartialTicks(),
                KirinoConfig.terrainRadius());
        camera.getWorldOffset(position);
        renderer.prepare(camera.getProjectionMatrix(), camera.getViewRotationMatrix(), position.x, position.y, position.z,
                width, height, environment);
    }
}
