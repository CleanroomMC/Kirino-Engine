package com.cleanroommc.kirino.engine.render.usage.scene.callback;

import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateCallback;
import com.cleanroommc.kirino.ecs.api.entity.callback.EntityCreateContext;
import com.cleanroommc.kirino.engine.render.usage.ecs.component.MeshletComponent;
import com.cleanroommc.kirino.engine.render.usage.scene.gpu_meshlet.MeshletGpuRegistry;
import com.cleanroommc.kirino.engine.resource.ResourceSlot;
import com.cleanroommc.kirino.engine.resource.ResourceStorage;
import org.jspecify.annotations.NonNull;

public class MeshletCreateCallback implements EntityCreateCallback.ValidationAware {

    private static final ClassValue<Boolean> WRITES_ID_ONLY = new ClassValue<>() {

        @Override
        protected Boolean computeValue(Class<?> type) {
            try {
                return type.getMethod("allocateMeshletID", MeshletComponent.class)
                        .getDeclaringClass() == MeshletGpuRegistry.class;
            } catch (NoSuchMethodException | SecurityException ignored) {
                return false;
            }
        }
    };

    private final ResourceStorage storage;
    private final ResourceSlot<MeshletGpuRegistry> meshletGpuRegistry;

    public MeshletCreateCallback(ResourceStorage storage, ResourceSlot<MeshletGpuRegistry> meshletGpuRegistry) {
        this.storage = storage;
        this.meshletGpuRegistry = meshletGpuRegistry;
    }

    @Override
    public void beforeCreate(@NonNull EntityCreateContext createContext) {
        allocate(createContext);
    }

    @Override
    public boolean prepareForCommit(@NonNull EntityCreateContext createContext) {
        if (getClass() != MeshletCreateCallback.class) {
            beforeCreate(createContext);
            return false;
        }

        MeshletGpuRegistry registry = allocate(createContext);
        return WRITES_ID_ONLY.get(registry.getClass());
    }

    private MeshletGpuRegistry allocate(EntityCreateContext createContext) {
        MeshletComponent meshletComponent = createContext.getComponent(MeshletComponent.class);
        MeshletGpuRegistry registry = storage.get(meshletGpuRegistry);
        registry.allocateMeshletID(meshletComponent);
        return registry;
    }
}
