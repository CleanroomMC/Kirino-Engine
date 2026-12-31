package com.cleanroommc.test.kirino.gl;

import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugProtocol;
import com.cleanroommc.kirino.engine.render.core.debug.shader.ShaderDebugResource;
import com.cleanroommc.kirino.engine.render.core.shader.ImmediateShaderAccess;
import com.cleanroommc.kirino.engine.render.core.shader.ShaderRegistry;
import com.cleanroommc.kirino.engine.render.core.shader.compile.ShaderCompileOptions;
import com.cleanroommc.kirino.gl.GLResourceManager;
import com.cleanroommc.kirino.gl.binding.BindingPlan;
import com.cleanroommc.kirino.gl.binding.BindingSet;
import com.cleanroommc.kirino.gl.shader.DefaultShaderAnalyzer;
import com.cleanroommc.kirino.gl.shader.ShaderType;
import com.cleanroommc.kirino.utils.ResourceLocation;
import com.cleanroommc.test.kirino.gl.ext.GLTestExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL43;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(GLTestExtension.class)
class ShaderDebugInfraTest {

    private static void run(
            String source,
            int capacity,
            int invocations,
            Consumer<ShaderDebugResource.Capture> check) {

        GLTestExtension.assumeInitialized();
        GLTestExtension.assumeGL46();
        GLTestExtension.submit(() -> {
            try (var scope = GLResourceManager.openScope(); var debug = new ShaderDebugResource(capacity)) {
                var location = new ResourceLocation("kirino:testdata/debug/" + source + ".comp");
                for (boolean enabled : new boolean[]{false, true}) {
                    var registry = new ShaderRegistry(enabled);
                    registry.register(GLTestExtension.logger(), location, ShaderCompileOptions.DEFAULT);
                    registry.submitToGL();
                    registry.analyze(new DefaultShaderAnalyzer());
                    var program = registry.newShaderProgram(true, location);
                    assertEquals(enabled, program.refl().storageBlock(ShaderDebugResource.KEY.name()).isPresent());
                    if (!enabled) {
                        continue;
                    }
                    var plan = new BindingPlan.Builder(new BindingPlan.Limits(0, 0, 0, 8), 1)
                            .reserve(BindingPlan.Target.STORAGE, 0, 5).reflect(0, program).build();
                    plan.install(0, program);
                    var bindings = new BindingSet(plan);
                    bindings.set(plan.slot(ShaderDebugResource.KEY), debug.bufferId());
                    bindings.apply(0);
                    program.use();
                    for (var stage : new ShaderType[]{ShaderType.COMPUTE, ShaderType.FRAGMENT, ShaderType.COMPUTE}) {
                        debug.begin(stage, ShaderDebugProtocol.ANY, ShaderDebugProtocol.ANY);
                        GL43.glDispatchCompute(invocations, 1, 1);
                        debug.end();
                        GL11.glFinish();
                        var capture = debug.poll();
                        assertNotNull(capture);
                        if (stage == ShaderType.FRAGMENT) {
                            assertEquals(0, capture.attempted());
                            assertEquals(0, capture.streams());
                            assertTrue(capture.samples().isEmpty());
                        } else {
                            check.accept(capture);
                        }
                    }
                    program.use0();
                }
                assertEquals(GL11.GL_NO_ERROR, GL11.glGetError());
            }
        }).join();
    }

    @Test
    void testImmediateShaderNoTrace() {
        GLTestExtension.assumeInitialized();
        GLTestExtension.assumeGL46();
        GLTestExtension.submit(() -> {
            try (var scope = GLResourceManager.openScope()) {
                var location = new ResourceLocation("kirino:testdata/debug/trace.comp");
                var registry = new ShaderRegistry(true);
                var enabled = registry.register(GLTestExtension.logger(), location, ShaderCompileOptions.DEFAULT);
                assertTrue(enabled.getShaderSource().contains(ShaderDebugProtocol.STORAGE_BLOCK));

                var access = new ImmediateShaderAccess();
                var analyzer = new DefaultShaderAnalyzer();
                var shader = access.makeShader(location, analyzer, ShaderCompileOptions.DEFAULT);
                assertFalse(shader.getShaderSource().contains(ShaderDebugProtocol.STORAGE_BLOCK));
                access.submitToGL(shader);
                var program = access.makeProgram(true, shader);
                assertTrue(program.refl().storageBlocks().isEmpty());

                for (var feature : List.of(ShaderDebugProtocol.ENABLED_FEATURE, ShaderDebugProtocol.DISABLED_FEATURE)) {
                    var options = new ShaderCompileOptions(Map.of(), Set.of(feature), List.of());
                    assertThrows(IllegalArgumentException.class, () -> access.makeShader(location, analyzer, options));
                }
            }
        }).join();
    }

    @Test
    void testVec3Streams() {
        run("streams", 1 << 15, 1, capture -> {
            assertEquals(2, capture.streams());
            assertEquals(5, capture.attempted());
            for (int i = 0; i < 5; i++) {
                int stream = i < 3 ? 0 : 1;
                assertEquals(new ShaderDebugResource.Sample(GL43.GL_COMPUTE_SHADER, 0, stream,
                        i + 1, i + 1, i + 1, 1), capture.samples().get(i));
            }
        });
    }

    @Test
    void testConcurrentCounters() {
        run("counters", 128, 512, capture -> {
            assertEquals(512, capture.streams());
            assertEquals(512, capture.attempted());
            assertEquals(128, capture.samples().size());
            assertEquals(29, capture.counter(2));
            assertEquals(512, capture.counter(3));
            assertEquals(1024, capture.counter(4));
            assertEquals(29, capture.counter(5));
            assertEquals(31, capture.counter(6));
            assertEquals(17, capture.counter(7));
            var values = new HashSet<Float>();
            var streams = new HashSet<Integer>();
            for (var sample : capture.samples()) {
                assertTrue(values.add(sample.x()));
                assertTrue(streams.add(sample.invocation()));
            }
        });
    }

    @Test
    void testIndexedRecords() {
        run("records", 4, 1, capture -> {
            assertEquals(2, capture.attempted());
            assertEquals(new ShaderDebugResource.Sample(GL43.GL_COMPUTE_SHADER, 0, 123, 4, 5, 6, 1),
                    capture.samples().getFirst());
            assertEquals(new ShaderDebugResource.Sample(GL43.GL_COMPUTE_SHADER, 7, 123, 4, 5, 6, 1),
                    capture.samples().getLast());
        });
    }

    @Test
    void testSparseWrites() {
        run("sparse", 4, 1, capture -> {
            assertEquals(5, capture.attempted());
            assertEquals(2, capture.samples().size());
            assertNull(capture.recordAt(0));
            assertNull(capture.recordAt(2));
            assertSame(capture.recordAt(1), capture.samples().getFirst());
            assertSame(capture.recordAt(3), capture.samples().getLast());
            assertEquals(new ShaderDebugResource.Sample(GL43.GL_COMPUTE_SHADER, 0, 42, 1, 1, 1, 1), capture.recordAt(1));
            assertEquals(new ShaderDebugResource.Sample(GL43.GL_COMPUTE_SHADER, 0, -1, 3, 3, 3, 1), capture.recordAt(3));
        });
    }
}
