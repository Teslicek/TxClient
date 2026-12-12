package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;

public final class FadedInTerrain {

    private static final String                              DEFINE     = "TX_SECTIONS_VISIBLE";
    private static final String                              VERTEX     = "shaders/core/terrain.vsh";
    private static final String                              FRAGMENT   = "shaders/core/terrain.fsh";
    private static final String                              FADE       = "    chunkVisibility = mix(1.0, ChunkVisibility, clamp((dist - chunkFullyVisibleRange) / chunkFullyVisibleRange, 0.0, 1.0));\n";
    private static final String                              FINAL      = "vec4 calculateFinalColor(vec4 color) {\n";
    private static final String                              ACCUMULATE = "    #ifdef OIT_ACCUMULATE\n    color = sampleColorForAccumulation(color);\n";
    private static final String                              FOG        = "#if defined(" + DEFINE + ") && !defined(IMPROVED_FOG)\n    color.rgb = mix(color.rgb, FogColor.rgb, max(linear_fog_value(sphericalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd), linear_fog_value(cylindricalVertexDistance, FogRenderDistanceStart, FogRenderDistanceEnd)));\n#else\n";
    private static final Set<String>                         PATCHED    = ConcurrentHashMap.newKeySet();
    private static final Map<RenderPipeline, RenderPipeline> VISIBLE    = new ConcurrentHashMap<>();

    private FadedInTerrain() {
    }

    public static String patch(Identifier location, String source) {
        if (!location.getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
            return source;

        String path = location.getPath();

        if (path.equals(VERTEX))
            return patched(path, source, occurs(source, FADE), source.replace(FADE, "#ifdef " + DEFINE + "\n    chunkVisibility = 1.0;\n#else\n" + FADE + "#endif\n"));

        if (path.equals(FRAGMENT))
            return patched(path, source, occurs(source, FINAL) && occurs(source, ACCUMULATE), source.replace(FINAL, FINAL + FOG).replace(ACCUMULATE, "#endif\n" + ACCUMULATE));

        return source;
    }

    public static RenderPipeline pipeline(RenderPipeline vanilla) {
        if (PATCHED.size() != 2)
            return vanilla;

        return VISIBLE.computeIfAbsent(vanilla, key -> RenderPipeline.builder(PipelineCopy.of(key, key.getDepthStencilState())).withLocation(Identifier.fromNamespaceAndPath("txoptimizations", key.getLocation().getPath() + "_faded_in")).withShaderDefine(DEFINE).build());
    }

    private static String patched(String path, String source, boolean matches, String result) {
        if (!matches) {
            PATCHED.remove(path);

            return source;
        }

        PATCHED.add(path);

        return result;
    }

    private static boolean occurs(String source, String part) {
        int first = source.indexOf(part);

        return first >= 0 && source.indexOf(part, first + 1) < 0;
    }
}
