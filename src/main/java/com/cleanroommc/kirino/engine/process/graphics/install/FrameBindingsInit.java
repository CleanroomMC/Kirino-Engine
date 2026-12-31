package com.cleanroommc.kirino.engine.process.graphics.install;

import com.cleanroommc.kirino.KirinoClientCore;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugFrame;
import com.cleanroommc.kirino.engine.render.core.pipeline.FrameBindings;
import com.cleanroommc.kirino.engine.world.context.GraphicsWorldView;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;

import java.util.ArrayList;

final class FrameBindingsInit {

    static void init(GraphicsWorldView context) {
        var storage = context.storage();
        var structure = context.rs();
        var programs = new ArrayList<ShaderProgram>();
        programs.addAll(context.shaderbb().terrain.preparation(storage));
        programs.addAll(structure.terrainResolvePassDesc.acquire().programs(storage));
        programs.add(storage.get(context.shaderbb().terrain.manifold));
        programs.add(storage.get(context.shaderbb().terrain.manifoldNormals));
        programs.add(storage.get(context.shaderbb().terrain.manifoldPatches));
        programs.addAll(structure.terrainTranslucentPassDesc.acquire().programs(storage));
        if (structure.enablePostProcessing) {
            programs.addAll(context.ext().postProcessingManager.programs(storage));
        }
        programs.addAll(structure.toneMappingPassDesc.acquire().programs(storage));

        var knowledge = storage.get(context.graphicsb().glKnowledge);
        var renderer = storage.get(context.graphicsb().renderer);
        var bindings = new FrameBindings(KirinoClientCore.GL_DEVICE_INFO, programs, knowledge);
        renderer.installBindings(bindings);
        KirinoClientCore.DEBUG_SERVICE.register(ShaderDebugFrame.class, bindings.debugFrame);
    }
}
