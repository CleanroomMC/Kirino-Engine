package com.cleanroommc.kirino.engine.render.core.shader;

import com.cleanroommc.kirino.engine.render.core.shader.compile.KsmlShaderCompiler;
import com.cleanroommc.kirino.engine.render.core.shader.compile.ShaderCompileOptions;
import com.cleanroommc.kirino.gl.shader.Shader;
import com.cleanroommc.kirino.gl.shader.ShaderAnalyzer;
import com.cleanroommc.kirino.gl.shader.ShaderProgram;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.cleanroommc.kirino.utils.MinecraftResourceUtils;
import com.cleanroommc.kirino.utils.ReflectionUtils;
import com.cleanroommc.kirino.utils.ResourceLocation;
import com.google.common.base.Preconditions;
import org.apache.logging.log4j.Logger;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class ShaderRegistry {

    private final KsmlShaderCompiler compiler;
    private final Map<ResourceLocation, Shader> shaders = new HashMap<>();

    public ShaderRegistry(boolean enableShaderDebug) {
        compiler = new KsmlShaderCompiler(
                rl -> MinecraftResourceUtils.readText(rl, MinecraftResourceUtils.NewLineType.BACK_SLASH_N),
                enableShaderDebug);
    }

    /**
     * This step is purely string manipulation and parsing. No GL submissions involved.
     */
    @NonNull
    public Shader register(
            @NonNull Logger logger,
            net.minecraft.util.@NonNull ResourceLocation rl,
            @Nullable ShaderCompileOptions options) {

        Preconditions.checkNotNull(rl);

        return register(logger, new ResourceLocation(rl.getNamespace(), rl.getPath()), options);
    }

    /**
     * This step is purely string manipulation and parsing. No GL submissions involved.
     */
    @NonNull
    public Shader register(
            @NonNull Logger logger,
            @NonNull ResourceLocation rl,
            @Nullable ShaderCompileOptions options) {

        Preconditions.checkNotNull(logger);
        Preconditions.checkNotNull(rl);

        String rawRl = rl.toString();
        int lastDot = rawRl.lastIndexOf('.');
        if (lastDot == -1) {
            throw new IllegalStateException("Invalid Shader ResourceLocation " + rawRl + ". Can't parse the shader type.");
        }
        String suffix = rawRl.substring(lastDot + 1);
        ShaderType shaderType = ShaderType.parse(suffix);
        if (shaderType == null) {
            throw new IllegalStateException("Invalid Shader ResourceLocation " + rawRl + ". Can't parse the shader type.");
        }

        String shaderSource = compiler.compile(rl, shaderType, options == null ? ShaderCompileOptions.DEFAULT : options);

        logger.debug("{} Shader \"{}\" assembled:\n{}",
                shaderType.toString(),
                rawRl,
                shaderSource);

        Shader shader = MethodHolder.initShader(shaderSource, rawRl, shaderType);

        shaders.put(rl, shader);
        return shader;
    }

    public void submitToGL() {
        for (Shader shader : shaders.values()) {
            shader.compile();
        }
        boolean invalid = false;
        StringBuilder builder = new StringBuilder();
        builder.append("GLSL Shader Compilation Error:\n");
        for (Shader shader : shaders.values()) {
            if (!shader.isValid()) {
                invalid = true;
                builder.append("[Error from ").append(shader.getShaderName()).append("]: ");
                builder.append(shader.getErrorLog()).append("\n");
            }
        }
        if (invalid) {
            throw new RuntimeException(builder.toString());
        }
    }

    public void analyze(ShaderAnalyzer analyzer) {
        for (Shader shader : shaders.values()) {
            shader.analyze(analyzer);
        }
    }

    @NonNull
    public ShaderProgram newShaderProgram(@NonNull String @NonNull ... shaderRLs) {
        return newShaderProgram(false, shaderRLs);
    }

    @NonNull
    public ShaderProgram newShaderProgram(boolean dsa, @NonNull String @NonNull ... shaderRLs) {
        Preconditions.checkNotNull(shaderRLs);

        return newShaderProgram(dsa, Arrays
                .stream(shaderRLs)
                .map(ResourceLocation::new)
                .toArray(ResourceLocation[]::new));
    }

    @NonNull
    public ShaderProgram newShaderProgram(net.minecraft.util.@NonNull ResourceLocation @NonNull ... shaderRLs) {
        return newShaderProgram(false, shaderRLs);
    }

    @NonNull
    public ShaderProgram newShaderProgram(boolean dsa, net.minecraft.util.@NonNull ResourceLocation @NonNull ... shaderRLs) {
        Preconditions.checkNotNull(shaderRLs);

        return newShaderProgram(dsa, Arrays
                .stream(shaderRLs)
                .map(rl -> new ResourceLocation(rl.getNamespace(), rl.getPath()))
                .toArray(ResourceLocation[]::new));
    }

    @NonNull
    public ShaderProgram newShaderProgram(@NonNull ResourceLocation @NonNull ... shaderRLs) {
        return newShaderProgram(false, shaderRLs);
    }

    @NonNull
    public ShaderProgram newShaderProgram(boolean dsa, @NonNull ResourceLocation @NonNull ... shaderRLs) {
        Preconditions.checkNotNull(shaderRLs);

        for (ResourceLocation rl : shaderRLs) {
            Preconditions.checkNotNull(rl);

            if (!shaders.containsKey(rl)) {
                throw new IllegalStateException("Shader \"" +  rl + "\" isn't registered.");
            }
        }

        Shader[] shaders1 = new Shader[shaderRLs.length];
        for (int i = 0; i < shaders1.length; i++) {
            shaders1[i] = shaders.get(shaderRLs[i]);
        }
        return MethodHolder.initShaderProgram(dsa, shaders1);
    }

    private static final class MethodHolder {
        static final ShaderDelegate DELEGATE;

        static {
            DELEGATE = new ShaderDelegate(
                    ReflectionUtils.getConstructor(Shader.class, String.class, String.class, ShaderType.class),
                    ReflectionUtils.getConstructor(ShaderProgram.class, boolean.class, Shader[].class));

            Preconditions.checkNotNull(DELEGATE.shaderCtor());
            Preconditions.checkNotNull(DELEGATE.shaderProgramCtor());
        }

        /**
         * @see Shader#Shader(String, String, ShaderType)
         */
        static Shader initShader(String shaderSource, String shaderName, ShaderType shaderType) {
            try {
                return (Shader) DELEGATE.shaderCtor().invokeExact(shaderSource, shaderName, shaderType);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }

        /**
         * @see ShaderProgram#ShaderProgram(boolean, Shader...)
         */
        static ShaderProgram initShaderProgram(boolean dsa, Shader... shaders) {
            try {
                return (ShaderProgram) DELEGATE.shaderProgramCtor().invokeExact(dsa, shaders);
            } catch (Throwable e) {
                throw new RuntimeException(e);
            }
        }

        record ShaderDelegate(
                MethodHandle shaderCtor,
                MethodHandle shaderProgramCtor) {
        }
    }
}
