package com.cleanroommc.kirino.engine.render.core.shader.compile;

import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugProtocol;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.cleanroommc.kirino.utils.ResourceLocation;
import com.cleanroommc.ksmlc.KSMLCompiler;
import com.cleanroommc.ksmlc.SourceFile;
import com.google.common.base.Preconditions;
import org.jspecify.annotations.NonNull;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Pattern;

public final class KsmlShaderCompiler {

    private static final Pattern IMPORT = Pattern.compile("(?m)^\\h*//\\h*@import\\h+([a-zA-Z_]\\w*)");
    private static final Pattern REQUIRES = Pattern.compile("(?m)^\\h*@requires\\h+([a-zA-Z_]\\w*)");
    private static final Pattern PREAMBLE = Pattern.compile("(?m)^#(?:version|extension)\\b[^\\n]*\\n");

    private final Function<ResourceLocation, String> loader;
    private final boolean enableShaderDebug;

    public KsmlShaderCompiler(@NonNull Function<ResourceLocation, String> loader, boolean enableShaderDebug) {
        Preconditions.checkNotNull(loader);

        this.loader = loader;
        this.enableShaderDebug = enableShaderDebug;
    }

    private String read(ResourceLocation location) {
        return Preconditions.checkNotNull(loader.apply(location),
            "Missing shader source \"%s\".", location);
    }

    private void load(String name, ShaderCompileOptions options, Map<String, SourceFile> modules) {
        if (modules.containsKey(name)) {
            return;
        }

        ResourceLocation location = options.modules().getOrDefault(name, new ResourceLocation("kirino", "shaders/libs/" + name + ".ksml"));
        String source = read(location);
        modules.put(name, SourceFile.fromString(location.toString(), source));
        var requires = REQUIRES.matcher(source);
        while (requires.find()) {
            load(requires.group(1), options, modules);
        }
    }

    /**
     * Must pass your custom KSML libs with {@link ShaderCompileOptions#modules()}.
     * Kirino KSML libs are provided by default. No need to include.
     */
    @NonNull
    public String compile(
            @NonNull ResourceLocation location,
            @NonNull ShaderType stage,
            @NonNull ShaderCompileOptions options) {

        Preconditions.checkNotNull(location);
        Preconditions.checkNotNull(stage);
        Preconditions.checkNotNull(options);

        String source = read(location);
        var imports = IMPORT.matcher(source);
        if (!imports.find() && options.declarations().isEmpty() && options.features().isEmpty()) {
            return source;
        }

        Map<String, SourceFile> modules = new LinkedHashMap<>();
        imports.reset();
        while (imports.find()) {
            load(imports.group(1), options, modules);
        }

        var features = new HashSet<>(options.features());
        Preconditions.checkArgument(!features.contains(ShaderDebugProtocol.ENABLED_FEATURE)
                        && !features.contains(ShaderDebugProtocol.DISABLED_FEATURE),
                "Trace features are reserved by Kirino.");

        features.add(enableShaderDebug ? ShaderDebugProtocol.ENABLED_FEATURE : ShaderDebugProtocol.DISABLED_FEATURE);
        var compiler = new KSMLCompiler(
                SourceFile.fromString(location.toString(), source),
                modules.values().toArray(SourceFile[]::new),
                features.toArray(String[]::new));

        String glsl;
        var messages = new ByteArrayOutputStream();
        try (var stream = new PrintStream(messages, true, StandardCharsets.UTF_8)) {
            glsl = compiler.compile(stream, false);
        } catch (RuntimeException failure) {
            throw new IllegalArgumentException("KSML compilation failed for \"" + location + "\".\n"
                    + messages.toString(StandardCharsets.UTF_8), failure);
        }

        boolean trace = enableShaderDebug && modules.containsKey(ShaderDebugProtocol.MODULE);
        if (trace || !options.declarations().isEmpty()) {
            var directives = PREAMBLE.matcher(glsl);
            int end = 0;
            while (directives.find() && glsl.substring(end, directives.start()).isBlank()) {
                end = directives.end();
            }
            StringBuilder header = new StringBuilder();
            if (trace) {
                header.append("#define KIRINO_DEBUG\n")
                        .append("#define KIRINO_STAGE ").append(stage.glValue).append("u\n")
                        .append("#define KIRINO_DEBUG_COUNTERS ").append(ShaderDebugProtocol.COUNTERS).append("u\n")
                        .append(read(new ResourceLocation(ShaderDebugProtocol.STORAGE_SOURCE))).append('\n');
            }
            for (ResourceLocation declaration : options.declarations()) {
                header.append(read(declaration)).append('\n');
            }
            glsl = glsl.substring(0, end) + header + glsl.substring(end);
        }
        return glsl;
    }
}
