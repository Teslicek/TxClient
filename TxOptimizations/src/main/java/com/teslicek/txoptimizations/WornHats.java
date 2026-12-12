package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

public final class WornHats {

    private static final String                              DEFINE        = "TX_NO_WORN_HATS";
    private static final Identifier                          ITEM_SHADER   = Identifier.withDefaultNamespace("core/item");
    private static final String                              VERTEX_FILE   = "shaders/core/item.vsh";
    private static final String                              FRAGMENT_FILE = "shaders/core/item.fsh";
    private static final String                              MAIN          = "void main() {\n";
    private static final String                              HAT_CALL      = "hat_vertex(Position, Color, UV0, hatData, hatLocal, hatRay)";
    private static final String                              NO_HAT        = "#ifdef " + DEFINE + "\nint txoptimizations_noHat(out vec4 data, out vec3 local, out vec3 ray) {\n    data = vec4(0.);\n    local = vec3(0.);\n    ray = vec3(0.);\n    return HAT_NONE;\n}\n#define hat_vertex(position, color, uv, data, local, ray) txoptimizations_noHat(data, local, ray)\n#endif\n\n";
    private static final String                              DEPTH_START   = "    gl_FragDepth = gl_FragCoord.z;\n\n    if (hatData.x > .5) {\n";
    private static final String                              DEPTH_END     = "        gl_FragDepth = depth;\n        return;\n    }\n";
    private static final String                              VERTEX_MARK   = "txoptimizations_noHat";
    private static final String                              FRAGMENT_MARK = "#ifndef " + DEFINE + "\n";
    private static final Set<String>                         PATCHED       = ConcurrentHashMap.newKeySet();
    private static final Map<RenderPipeline, RenderPipeline> VARIANTS      = new ConcurrentHashMap<>();

    private static boolean drawing;

    private WornHats() {
    }

    public static String patch(Identifier location, String source) {
        if (!location.getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
            return source;

        String path = location.getPath();

        if (path.equals(VERTEX_FILE)) {
            boolean patchable = source.contains(HAT_CALL) && count(source, MAIN) == 1;

            track(path, patchable);

            return patchable ? source.replace(MAIN, NO_HAT + MAIN) : source;
        }

        if (path.equals(FRAGMENT_FILE)) {
            boolean patchable = count(source, DEPTH_START) == 1 && count(source, DEPTH_END) == 1;

            track(path, patchable);

            return patchable ? source.replace(DEPTH_START, FRAGMENT_MARK + DEPTH_START).replace(DEPTH_END, DEPTH_END + "#endif\n") : source;
        }

        return source;
    }

    public static void beginDrawing() {
        if (drawing)
            throw new IllegalStateException("Items without worn hats are already being drawn");

        drawing = true;
    }

    public static void endDrawing() {
        drawing = false;
    }

    public static RenderPipeline pipeline(RenderPipeline pipeline) {
        if (!drawing || PATCHED.size() != 2 || !ITEM_SHADER.equals(pipeline.getShaders().get(ShaderType.FRAGMENT)))
            return pipeline;

        return VARIANTS.computeIfAbsent(pipeline, WornHats::variantOf);
    }

    public static List<PipelineCache.Key> variants(Collection<PipelineCache.Key> pipelines, ShaderSource shaders) {
        String vertex   = shaders.getShader(ITEM_SHADER, ShaderType.VERTEX);
        String fragment = shaders.getShader(ITEM_SHADER, ShaderType.FRAGMENT);

        if (vertex == null || fragment == null || !vertex.contains(VERTEX_MARK) || !fragment.contains(FRAGMENT_MARK))
            return List.of();

        List<PipelineCache.Key> variants = new ArrayList<>();

        for (PipelineCache.Key key : pipelines) {
            if (ITEM_SHADER.equals(key.pipeline().getShaders().get(ShaderType.FRAGMENT)))
                variants.add(new PipelineCache.Key(VARIANTS.computeIfAbsent(key.pipeline(), WornHats::variantOf), key.subpass()));
        }

        return variants;
    }

    private static void track(String path, boolean patched) {
        if (patched)
            PATCHED.add(path);
        else
            PATCHED.remove(path);
    }

    private static RenderPipeline variantOf(RenderPipeline pipeline) {
        DepthStencilState depth = pipeline.getDepthStencilState();

        if (depth == null)
            throw new IllegalStateException(pipeline.getLocation() + " draws items without a depth test");

        return RenderPipeline.builder(PipelineCopy.of(pipeline, depth)).withLocation(Identifier.fromNamespaceAndPath("txoptimizations", pipeline.getLocation().getPath() + "_hat_free")).withShaderDefine(DEFINE).build();
    }

    private static int count(String source, String part) {
        int found = 0;

        for (int index = source.indexOf(part); index >= 0; index = source.indexOf(part, index + part.length()))
            found ++;

        return found;
    }
}
