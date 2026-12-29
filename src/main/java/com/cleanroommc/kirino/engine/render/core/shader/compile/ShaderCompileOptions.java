package com.cleanroommc.kirino.engine.render.core.shader.compile;

import com.cleanroommc.kirino.utils.ResourceLocation;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @param modules Custom KSML libs, excluding Kirino ones
 * @param features KSML compile features
 * @param declarations Declarations to be added right after GLSL directives
 */
public record ShaderCompileOptions(
        @NonNull Map<String, ResourceLocation> modules,
        @NonNull Set<String> features,
        @NonNull List<ResourceLocation> declarations) {

    public static final ShaderCompileOptions DEFAULT = new ShaderCompileOptions(Map.of(), Set.of(), List.of());

    public ShaderCompileOptions {
        Preconditions.checkNotNull(modules);
        Preconditions.checkNotNull(features);
        Preconditions.checkNotNull(declarations);

        modules = Map.copyOf(modules);
        features = Set.copyOf(features);
        declarations = List.copyOf(declarations);
    }
}
