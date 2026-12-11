package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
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

    private static final String                              DEFINE         = "TX_FAR_PLANE";
    private static final String                              POSITION       = "gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);";
    private static final Set<String>                         SHADERS        = Set.of("shaders/core/sky.vsh", "shaders/core/stars.vsh", "shaders/core/position_color.vsh", "shaders/core/position_tex.vsh");
    private static final Set<String>                         PATCHED        = ConcurrentHashMap.newKeySet();
    private static final DepthStencilState                   BEHIND_TERRAIN = new DepthStencilState(CompareOp.GREATER_THAN_OR_EQUAL, false);
    private static final DepthStencilState                   FAR_BOUNDS     = new DepthStencilState(CompareOp.ALWAYS_PASS, false);
    private static final boolean                             SKYBOXIFY      = FabricLoader.getInstance().isModLoaded("skyboxify");
    private static final Map<RenderPipeline, RenderPipeline> BEHIND         = new ConcurrentHashMap<>();
    private static final Map<RenderPipeline, RenderPipeline> BOUNDED        = new ConcurrentHashMap<>();

    private static SkyRenderer    deferredRenderer;
    private static SkyRenderState deferredState;
    private static Vector4f       deferredFog;
    private static boolean        drawing;
    private static boolean        drawingEnd;

    private SkyFarPlane() {
    }

    public static String patch(Identifier location, String source) {
        if (!location.getNamespace().equals(Identifier.DEFAULT_NAMESPACE) || !SHADERS.contains(location.getPath()))
            return source;

        if (!source.contains(POSITION)) {
            PATCHED.remove(location.getPath());

            return source;
        }

        PATCHED.add(location.getPath());

        return source.replace(POSITION, POSITION + "\n#ifdef " + DEFINE + "\n    gl_Position.z = 0.0;\n#endif");
    }

    public static boolean canDefer(SkyRenderState state, boolean improvedTransparency) {
        if (improvedTransparency || SKYBOXIFY || state.hasSkyOccluder)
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
            case SKY_OCCLUDER -> throw new IllegalStateException("A deferred sky drew a sky occluder");
        };
    }

    private static RenderPipeline behind(RenderPipeline vanilla, String name) {
        return BEHIND.computeIfAbsent(vanilla, key -> RenderPipeline.builder(copy(key, BEHIND_TERRAIN)).withLocation(location(name)).withShaderDefine(DEFINE).build());
    }

    private static RenderPipeline bounded(RenderPipeline vanilla, String name) {
        return BOUNDED.computeIfAbsent(vanilla, key -> RenderPipeline.builder(copy(key, FAR_BOUNDS)).withLocation(location(name)).build());
    }

    private static RenderPipeline.Snippet copy(RenderPipeline vanilla, DepthStencilState depth) {
        ColorTargetState[] targets = vanilla.getColorTargetStates().toArray(new ColorTargetState[0]);

        return new RenderPipeline.Snippet(vanilla.getShaders(), Optional.of(vanilla.getShaderDefines()), Optional.of(vanilla.getBindGroupLayouts()), targets, targets.length, Optional.of(depth), Optional.of(vanilla.getPolygonMode()), Optional.of(vanilla.isCull()), vanilla.getVertexFormatBindings().toArray(new VertexFormat[0]), Optional.of(vanilla.getPrimitiveTopology()), vanilla.pushConstantSize());
    }

    private static Identifier location(String name) {
        return Identifier.fromNamespaceAndPath("txoptimizations", "pipeline/" + name + "_far");
    }
}
