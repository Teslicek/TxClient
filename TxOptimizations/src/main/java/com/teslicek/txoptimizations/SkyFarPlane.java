package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.teslicek.txoptimizations.mixin.SkyRendererInvoker;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.SkyRenderer;
import net.minecraft.client.renderer.state.level.SkyRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.dimension.DimensionType;
import org.joml.Vector4f;

public final class SkyFarPlane {

    private record Patch(String anchor, String replacement) {
    }

    private static final String                              DEFINE         = "TX_FAR_PLANE";
    private static final String                              CAP_DEFINE     = "TX_OCCLUDER_CAP";
    private static final int                                 CAP_SEGMENTS   = 32;
    private static final String                              POSITION       = "gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);";
    private static final String                              OCCLUDER_MAIN  = "void main() {\n    vec2 position = fullscreen_triangle_position();\n\n    gl_Position = vec4(position, NEAR_PLANE_DEPTH, 1.0);";
    private static final String                              OCCLUDER_ALPHA = "void main() {\n    vec3 worldDirection = normalize(transpose(mat3(ModelViewMat)) * viewDirection);\n    float fragmentAngle = degrees(asin(clamp(worldDirection.y, -1.0, 1.0)));\n    float alpha = smoothstep(OcclusionStartAngle, OcclusionEndAngle, fragmentAngle);\n    fragColor = vec4(ColorModulator.rgb, alpha);";
    private static final Map<String, Patch>                  SHADERS        = Map.of("shaders/core/sky.vsh", farPosition(POSITION), "shaders/core/stars.vsh", farPosition(POSITION), "shaders/core/position_color.vsh", farPosition(POSITION), "shaders/core/position_tex.vsh", farPosition(POSITION), "shaders/core/sky_occluder.vsh", occluderCap(), "shaders/core/sky_occluder.fsh", occluderColor());
    private static final Set<String>                         PATCHED        = ConcurrentHashMap.newKeySet();
    private static final DepthStencilState                   BEHIND_TERRAIN = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
    private static final DepthStencilState                   CAP_DEPTH      = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, true);
    private static final ColorTargetState                    CAP_COLOR      = new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_NONE);
    private static final DepthStencilState                   FAR_BOUNDS     = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
    private static final boolean                             SKYBOXIFY      = FabricLoader.getInstance().isModLoaded("skyboxify");
    private static final Map<RenderPipeline, RenderPipeline> BEHIND         = new ConcurrentHashMap<>();
    private static final Map<RenderPipeline, RenderPipeline> BOUNDED        = new ConcurrentHashMap<>();
    private static final Map<RenderPipeline, RenderPipeline> CAPPED         = new ConcurrentHashMap<>();

    private static SkyRenderer    deferredRenderer;
    private static SkyRenderState deferredState;
    private static Vector4f       deferredFog;
    private static boolean        drawing;
    private static boolean        drawingEnd;
    private static boolean        capping;

    private SkyFarPlane() {
    }

    public static String patch(Identifier location, String source) {
        Patch patch = location.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) ? SHADERS.get(location.getPath()) : null;

        if (patch == null)
            return source;

        if (!source.contains(patch.anchor())) {
            PATCHED.remove(location.getPath());

            return source;
        }

        PATCHED.add(location.getPath());

        return source.replace(patch.anchor(), patch.replacement());
    }

    public static boolean canDefer(SkyRenderState state, boolean improvedTransparency) {
        if (improvedTransparency || SKYBOXIFY)
            return false;

        return state.skybox == DimensionType.Skybox.END || state.skybox == DimensionType.Skybox.OVERWORLD && PATCHED.size() == SHADERS.size();
    }

    public static void defer(SkyRenderer renderer, SkyRenderState state, Vector4f fogColor) {
        if (deferredState != null)
            throw new IllegalStateException("The previous frame's sky was never drawn");

        deferredRenderer = renderer;
        deferredState    = state;
        deferredFog      = fogColor;
    }

    public static boolean hasDeferred() {
        return deferredState != null;
    }

    public static void drawDeferred(RenderPass mainPass) {
        SkyRenderer    renderer = deferredRenderer;
        SkyRenderState state    = deferredState;
        Vector4f       fog      = deferredFog;

        deferredRenderer = null;
        deferredState    = null;
        deferredFog      = null;
        drawing          = true;
        drawingEnd       = state.skybox == DimensionType.Skybox.END;

        if (state.skybox == DimensionType.Skybox.OVERWORLD && state.hasSkyOccluder)
            drawOccluderCap(renderer, state, mainPass, fog);

        renderer.render(state, mainPass, fog);

        drawing    = false;
        drawingEnd = false;
    }

    public static RenderPipeline pipeline(SkyRenderer.SkyElement element, RenderPipeline vanilla) {
        if (!drawing)
            return vanilla;

        return switch (element) {
            case SKY_DISC -> behind(vanilla, "sky");
            case SUNRISE_SUNSET -> behind(vanilla, "sunrise_sunset");
            case STARS -> behind(vanilla, "stars");
            case CELESTIAL -> drawingEnd ? bounded(vanilla, "end_flash") : behind(vanilla, "celestial");
            case END_SKY -> bounded(vanilla, "end_sky");
            case SKY_OCCLUDER -> capping ? capped(vanilla) : behind(vanilla, "sky_occluder");
        };
    }

    public static int occluderVertices(int vertices) {
        return capping ? CAP_SEGMENTS * 3 : vertices;
    }

    private static void drawOccluderCap(SkyRenderer renderer, SkyRenderState state, RenderPass mainPass, Vector4f fog) {
        if (state.occluderStartAngle <= state.occluderEndAngle)
            throw new IllegalStateException("The sky occluder fades from " + state.occluderStartAngle + " to " + state.occluderEndAngle + " degrees, its opaque part is no longer below the horizon");

        capping = true;
        ((SkyRendererInvoker) renderer).txoptimizations$renderSkyOccluder(mainPass, fog);
        capping = false;
    }

    private static RenderPipeline behind(RenderPipeline vanilla, String name) {
        return BEHIND.computeIfAbsent(vanilla, key -> RenderPipeline.builder(PipelineCopy.of(key, BEHIND_TERRAIN)).withLocation(location(name)).withShaderDefine(DEFINE).build());
    }

    private static RenderPipeline capped(RenderPipeline vanilla) {
        return CAPPED.computeIfAbsent(vanilla, key -> RenderPipeline.builder(PipelineCopy.of(key, CAP_DEPTH)).withLocation(location("sky_occluder_cap")).withColorTargetState(CAP_COLOR).withShaderDefine(CAP_DEFINE).withShaderDefine("TX_CAP_SEGMENTS", CAP_SEGMENTS).withCull(false).build());
    }

    private static RenderPipeline bounded(RenderPipeline vanilla, String name) {
        return BOUNDED.computeIfAbsent(vanilla, key -> RenderPipeline.builder(PipelineCopy.of(key, FAR_BOUNDS)).withLocation(location(name)).build());
    }

    private static Identifier location(String name) {
        return Identifier.fromNamespaceAndPath("txoptimizations", "pipeline/" + name + "_far");
    }

    private static Patch farPosition(String position) {
        return new Patch(position, position + "\n#ifdef " + DEFINE + "\n    gl_Position.z = 0.0;\n#endif");
    }

    private static Patch occluderCap() {
        return new Patch(OCCLUDER_MAIN, """
            #ifdef TX_OCCLUDER_CAP
            layout(std140) uniform SkyOccluderInfo {
                float OcclusionStartAngle;
                float OcclusionEndAngle;
            };
            #endif

            void main() {
            #ifdef TX_OCCLUDER_CAP
                int triangle = gl_VertexIndex / 3;
                int corner = gl_VertexIndex - triangle * 3;
                float around = float(triangle + (corner == 2 ? 1 : 0)) * (6.28318530718 / float(TX_CAP_SEGMENTS));
                float elevation = radians(OcclusionEndAngle - 0.5);
                vec3 direction = corner == 0 ? vec3(0.0, -1.0, 0.0) : vec3(cos(elevation) * cos(around), sin(elevation), cos(elevation) * sin(around));
                gl_Position = ProjMat * ModelViewMat * vec4(direction, 0.0);
                gl_Position.z = 1.0e-30 * gl_Position.w;
                viewDirection = vec3(0.0);
                return;
            #endif
                vec2 position = fullscreen_triangle_position();

                gl_Position = vec4(position, NEAR_PLANE_DEPTH, 1.0);
            #ifdef TX_FAR_PLANE
                gl_Position.z = 0.0;
            #endif""");
    }

    private static Patch occluderColor() {
        return new Patch(OCCLUDER_ALPHA, """
            void main() {
            #ifdef TX_OCCLUDER_CAP
                fragColor = vec4(ColorModulator.rgb, 1.0);
                return;
            #endif
                vec3 worldDirection = normalize(transpose(mat3(ModelViewMat)) * viewDirection);
            #ifdef TX_FAR_PLANE
                if (worldDirection.y > sin(radians(OcclusionStartAngle)) + 1.0e-4)
                    discard;
            #endif
                float fragmentAngle = degrees(asin(clamp(worldDirection.y, -1.0, 1.0)));
                float alpha = smoothstep(OcclusionStartAngle, OcclusionEndAngle, fragmentAngle);
            #ifdef TX_FAR_PLANE
                if (alpha == 0.0)
                    discard;
            #endif
                fragColor = vec4(ColorModulator.rgb, alpha);""");
    }
}
