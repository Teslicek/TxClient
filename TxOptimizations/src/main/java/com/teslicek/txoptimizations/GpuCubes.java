package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.IndexType;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.teslicek.txoptimizations.mixin.PipelineCacheAccessor;
import com.teslicek.txoptimizations.mixin.RenderSystemPipelineCacheAccessor;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.oit.OitStage;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class GpuCubes {

    public static final int CUBE_VERTICES = CubeVertices.VERTICES;
    public static final int CUBE_INDICES  = CubeVertices.FACES * 6;
    public static final int QUAD_INDICES  = 6;
    public static final int POSE_BYTES    = 128;
    public static final int REF_BYTES     = 8;

    private static final String          DEFINE          = "TX_GPU_CUBES";
    private static final String          GLINT_SPECIAL   = "GLINT_SPECIAL";
    private static final Identifier      ENTITY_SHADER   = Identifier.withDefaultNamespace("core/entity");
    private static final Identifier      ITEM_SHADER     = Identifier.withDefaultNamespace("core/item");
    private static final String          ENTITY_FILE     = "shaders/core/entity.vsh";
    private static final String          ITEM_FILE       = "shaders/core/item.vsh";
    private static final String          EXTENSION       = "#extension GL_ARB_separate_shader_objects : require\n";
    private static final String          EXTENSIONS      = EXTENSION + "#ifdef " + DEFINE + "\n#extension GL_ARB_gpu_shader5 : require\n#extension GL_ARB_shading_language_packing : require\n#endif\n";
    private static final String          ENTITY_INPUTS   = "layout(location = 0) in vec3 Position;\nlayout(location = 1) in vec4 Color;\nlayout(location = 2) in vec2 UV0;\nlayout(location = 3) in ivec2 UV1;\nlayout(location = 4) in ivec2 UV2;\nlayout(location = 5) in vec3 Normal;\n";
    private static final String          ITEM_INPUTS     = "layout(location = 0) in vec3 Position;\nlayout(location = 1) in vec4 Color;\nlayout(location = 2) in vec2 UV0;\nlayout(location = 3) in ivec2 UV1;\nlayout(location = 4) in ivec2 UV2;\n#ifdef GLINT_SPECIAL\nlayout(location = 5) in vec2 UV3;\n#endif\nlayout(location = 6) in vec3 Normal;\n";
    private static final String          MAIN            = "void main() {\n";
    private static final String          LOAD            = MAIN + "#ifdef " + DEFINE + "\n    txLoadCube();\n#endif\n";
    private static final String          MARKER          = "txLoadCube";
    private static final int             STATIC_FLOATS   = 56;
    private static final int             QUAD_FLOATS     = 21;
    private static final int             QUAD_VERTICES   = 4;
    private static final int             QUAD_INSTANCE   = 1;
    private static final int             POSE_BASE_SHIFT = 1;
    private static final int             STATIC_BYTES    = STATIC_FLOATS * Float.BYTES;
    private static final int             CUBE_STATIC     = UniformIds.id("TxCubeStatic");
    private static final int             INITIAL_CUBES   = 4096;
    private static final int             RETIRE_FRAMES   = 4;
    private static final long            NORMALS_AT      = 80L;
    private static final long            TRUSTED_AT      = 116L;
    private static final BindGroupLayout LAYOUT          = BindGroupLayout.builder()
        .withUniform("TxCubeStatic", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT)
        .withUniform("TxPoseMatrix", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_FLOAT)
        .withUniform("TxPoseInfo", UniformType.TEXEL_BUFFER, GpuFormat.RGBA32_UINT)
        .withUniform("TxPoseCoords", UniformType.TEXEL_BUFFER, GpuFormat.RG16_SINT)
        .withUniform("TxPoseColor", UniformType.TEXEL_BUFFER, GpuFormat.RGBA8_UNORM)
        .withUniform("TxPoseNormal", UniformType.TEXEL_BUFFER, GpuFormat.RGBA8_SNORM)
        .withUniform("TxCubeRefs", UniformType.TEXEL_BUFFER, GpuFormat.RG32_UINT)
        .build();

    private static final int[]                               FACE_KEYS   = new int[CubeVertices.FACES];
    private static final List<GpuBuffer>                     RETIRED     = new ArrayList<>();
    private static final List<Long>                          RETIRED_AT  = new ArrayList<>();
    private static final StagedVertexBuffer.ExecuteInfo      EMPTY_INFO  = new StagedVertexBuffer.ExecuteInfo(null, null, IndexType.SHORT, 0, 0, 0, PrimitiveTopology.QUADS);
    private static final Set<Identifier>                     PATCHED     = new HashSet<>();
    private static final float[]                             QUAD        = new float[QUAD_FLOATS];
    private static final int[]                               AXIS_ROWS   = {1, 2, 0};

    private static int                     shaderGeneration = 1;
    private static float[]                 statics          = new float[STATIC_FLOATS * INITIAL_CUBES];
    private static int                     cubes;
    private static int                     uploadedCubes;
    private static @Nullable GpuBuffer     staticBuffer;
    private static @Nullable GpuBufferSlice staticSlice;
    private static int                     staticCapacity;
    private static int                     generation;
    private static PoseStack.@Nullable Pose partPose;
    private static int                     partLight;
    private static int                     partOverlay;
    private static int                     partColor;
    private static int                     partSlot;
    private static int                     partFirstRef;
    private static int                     partRefs;
    private static int                     partRawVertices;
    private static int                     itemOverlay;
    private static int                     itemColor;
    private static int                     itemLight;
    private static int                     itemSlot;
    private static @Nullable GpuCubeBatch  itemBatch;
    private static boolean                 reloaded;
    private static @Nullable GpuCubeDraw   pending;
    private static @Nullable PipelineCache checkedCache;

    private GpuCubes() {
    }

    public static String patch(Identifier location, String source) {
        if (!location.getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
            return source;

        String inputs = location.getPath().equals(ENTITY_FILE) ? ENTITY_INPUTS : location.getPath().equals(ITEM_FILE) ? ITEM_INPUTS : null;

        if (inputs == null || !source.contains(EXTENSION) || !source.contains(inputs) || !source.contains(MAIN))
            return source;

        return source.replace(EXTENSION, EXTENSIONS).replace(inputs, "#ifdef " + DEFINE + "\n" + loader() + "#else\n" + inputs + "#endif\n").replace(MAIN, LOAD);
    }

    public static int generation() {
        return generation;
    }

    public static int register(float[] values) {
        if (values.length > STATIC_FLOATS)
            throw new IllegalArgumentException("A flattened cube has " + values.length + " values, more than the " + STATIC_FLOATS + " a GPU cube holds");

        if ((cubes + 1) * STATIC_FLOATS > statics.length)
            statics = Arrays.copyOf(statics, statics.length * 2);

        System.arraycopy(values, 0, statics, cubes * STATIC_FLOATS, values.length);

        return cubes ++;
    }

    public static int registerQuad(BakedQuad quad) {
        putCorner(0, quad.position0(), quad.packedUV0());
        putCorner(1, quad.position1(), quad.packedUV1());
        putCorner(2, quad.position2(), quad.packedUV2());
        putCorner(3, quad.position3(), quad.packedUV3());
        QUAD[QUAD_FLOATS - 1] = quad.direction().ordinal();

        return register(QUAD);
    }

    public static @Nullable GpuCubeDraw beginPart(PoseStack.Pose pose, VertexConsumer builder, int light, int overlay, int color) {
        GpuCubeDraw draw = acceptingDraw(builder);

        if (draw == null)
            return null;

        partPose    = pose;
        partLight   = light;
        partOverlay = overlay;
        partColor   = color;
        partSlot    = -1;
        partRefs    = 0;

        return draw;
    }

    public static @Nullable GpuCubeDraw modelDraw(VertexConsumer builder) {
        GpuCubeDraw draw = acceptingDraw(builder);

        return draw == null || draw.txoptimizations$isSorted() || draw.txoptimizations$skin() != null ? null : draw;
    }

    public static int rawVertices(GpuCubeDraw draw, VertexConsumer builder) {
        return draw.txoptimizations$rawVertices() + ((DirectVertexBuffer) builder).txoptimizations$vertexCount();
    }

    public static boolean add(GpuCubeDraw draw, GpuCube cube, VertexConsumer builder, int hiddenFaces) {
        int shape = cube.txoptimizations$gpuIndex();

        if (shape < 0) {
            flushPart(draw);

            return false;
        }

        GpuCubeBatch batch = draw.txoptimizations$batch();

        if (partSlot < 0) {
            PoseStack.Pose pose = partPose;

            if (pose == null)
                throw new IllegalStateException("A GPU cube was added outside a model part");

            partSlot = batch.pose(pose, partLight, partOverlay, partColor);
        }

        int ref = batch.addRef(shape, partSlot);

        if (partRefs > 0 && ref != partFirstRef + partRefs)
            throw new IllegalStateException("A GPU cube got reference " + ref + " instead of " + (partFirstRef + partRefs) + " inside one model part");

        if (partRefs == 0) {
            partFirstRef    = ref;
            partRawVertices = rawVertices(draw, builder);
        }

        partRefs ++;

        if (draw.txoptimizations$isSorted()) {
            CubeVertices.faceKeys(partPose.pose(), statics, shape * STATIC_FLOATS, FACE_KEYS, 0);
            draw.txoptimizations$addSortedKeys(ref, FACE_KEYS, hiddenFaces);
        }

        return true;
    }

    public static void endPart(GpuCubeDraw draw) {
        flushPart(draw);
        partPose = null;
    }

    public static @Nullable GpuCubeDraw beginItem(VertexConsumer builder, int overlay) {
        GpuCubeDraw draw = acceptingDraw(builder);

        if (draw == null || draw.txoptimizations$isSorted())
            return null;

        itemOverlay = overlay;
        itemBatch   = null;

        return draw;
    }

    public static int itemPose(GpuCubeBatch batch, PoseStack.Pose pose, int color, int light) {
        if (batch != itemBatch || color != itemColor || light != itemLight) {
            itemSlot  = batch.pose(pose, light, itemOverlay, color);
            itemBatch = batch;
            itemColor = color;
            itemLight = light;
        }

        return itemSlot;
    }

    public static boolean accepts(VertexFormat format, PrimitiveTopology topology, @Nullable VertexSorting sorting, @Nullable PreparedRenderType prepared) {
        refreshShaders();

        if (prepared == null || format != DefaultVertexFormat.ENTITY || topology != PrimitiveTopology.QUADS || sorting != null && sorting != VertexSorting.DISTANCE_TO_ORIGIN)
            return false;

        RenderPipeline pipeline = prepared.pipelineProvider().apply(null);

        if (pipeline == null || !isEligible(pipeline))
            return false;

        for (OitStage stage : OitStage.values()) {
            RenderPipeline oit = prepared.pipelineProvider().apply(stage);

            if (oit != null && !isEligible(oit))
                return false;
        }

        return true;
    }

    public static RenderPipeline variant(RenderPipeline vanilla) {
        RenderPipeline variant = cubeVariant(vanilla);

        if (variant == null)
            throw new IllegalStateException(vanilla.getLocation() + " draws GPU cubes but cannot compute them in its vertex shader");

        return variant;
    }

    public static List<PipelineCache.Key> variants(Collection<PipelineCache.Key> pipelines, ShaderSource shaders) {
        List<PipelineCache.Key> variants = new ArrayList<>();

        for (PipelineCache.Key key : pipelines) {
            RenderPipeline pipeline = key.pipeline();
            Identifier     shader   = pipeline.getShaders().get(ShaderType.VERTEX);

            if ((ENTITY_SHADER.equals(shader) || ITEM_SHADER.equals(shader)) && isPatched(shaders, shader) && hasCubeInputs(pipeline))
                variants.add(new PipelineCache.Key(cubePipeline(pipeline), key.subpass()));
        }

        return variants;
    }

    public static void uploadStatic(GpuDevice device) {
        if (uploadedCubes == cubes && staticBuffer != null)
            return;

        if (staticBuffer == null || cubes > staticCapacity) {
            int capacity = Math.max(INITIAL_CUBES, Integer.highestOneBit(Math.max(1, cubes - 1)) << 1);

            if (staticBuffer != null)
                retire(staticBuffer);

            staticBuffer   = device.createBuffer(() -> "TxOptimizations GPU cube shapes", GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER | GpuBuffer.USAGE_MAP_WRITE, (long) capacity * STATIC_BYTES);
            staticSlice    = staticBuffer.slice(0L, (long) capacity * STATIC_BYTES);
            staticCapacity = capacity;
            uploadedCubes  = 0;
        }

        if (uploadedCubes == cubes)
            return;

        long offset = (long) uploadedCubes * STATIC_BYTES;
        long length = (long) (cubes - uploadedCubes) * STATIC_BYTES;

        try (GpuBufferSlice.MappedView view = staticBuffer.slice(offset, length).map(false, true)) {
            view.data().order(ByteOrder.nativeOrder()).asFloatBuffer().put(statics, uploadedCubes * STATIC_FLOATS, (cubes - uploadedCubes) * STATIC_FLOATS);
        }

        uploadedCubes = cubes;
    }

    public static void endFrame() {
        long now = ClientClock.frame();

        if (reloaded) {
            reloaded      = false;
            cubes         = 0;
            uploadedCubes = 0;
            generation ++;
        }

        for (int index = RETIRED.size() - 1; index >= 0; index --) {
            if (now - RETIRED_AT.get(index) < RETIRE_FRAMES)
                continue;

            RETIRED.remove(index).close();
            RETIRED_AT.remove(index);
        }
    }

    public static void retire(GpuBuffer buffer) {
        RETIRED.add(buffer);
        RETIRED_AT.add(ClientClock.frame());
    }

    public static StagedVertexBuffer.@Nullable ExecuteInfo executeInfo(StagedVertexBuffer staged, StagedVertexBuffer.Draw draw) {
        GpuCubeDraw cubes = (GpuCubeDraw) draw;

        if (pending != null)
            throw new IllegalStateException("A draw with GPU cubes was not drawn before the next draw");

        if (!cubes.txoptimizations$finishSegments())
            return staged.getExecuteInfo(draw);

        pending = cubes;

        if (draw.isEmpty())
            return EMPTY_INFO;

        return staged.getExecuteInfo(draw);
    }

    public static @Nullable GpuCubeDraw takePending() {
        GpuCubeDraw draw = pending;

        pending = null;

        return draw;
    }

    public static void bindCubes(RenderPass renderPass, GpuCubeBatch batch) {
        uploadStatic(RenderSystem.getDevice());
        ((TextureUniformBinding) renderPass).txoptimizations$setUniform(CUBE_STATIC, staticSlice);
        batch.bind(renderPass);
    }

    public static void drawShapes(RenderPass renderPass, GpuCubeBatch batch, int kind, int firstShape, int shapeCount) {
        RenderSystem.AutoStorageIndexBuffer indices  = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
        boolean                             appended = kind == GpuCubeDraw.SPLIT;
        boolean                             cubes    = kind == GpuCubeDraw.CUBES || appended;

        if (!cubes && kind != GpuCubeDraw.QUADS)
            throw new IllegalArgumentException("Unknown GPU shape kind " + kind);

        int count    = shapeCount * (cubes ? CUBE_INDICES : QUAD_INDICES);
        int first    = appended ? batch.appendedRefBase() + firstShape : firstShape;
        int instance = appended ? batch.appendedPoseBase() << POSE_BASE_SHIFT : cubes ? 0 : QUAD_INSTANCE;

        renderPass.setIndexBuffer(indices.getBuffer(count), indices.type());
        renderPass.drawIndexed(count, 1, 0, first * (cubes ? CUBE_VERTICES : QUAD_VERTICES), instance);
    }

    public static void requestIndices(int indexCount) {
        if (indexCount > 0)
            RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS).requestIndexCount(indexCount);
    }

    public static float[] shapes() {
        return statics;
    }

    public static int shapeFloats() {
        return STATIC_FLOATS;
    }

    public static void writePose(long address, PoseStack.Pose pose, int light, int overlay, int color, int @Nullable [] normals) {
        Matrix4f matrix = pose.pose();

        matrix.getToAddress(address);
        MemoryUtil.memPutInt(address + 64L, matrix.properties());
        MemoryUtil.memPutLong(address + 68L, VertexBytes.pairBits(overlay, light));
        MemoryUtil.memPutInt(address + 76L, VertexBytes.colorBits(color));

        if (pose.trustedNormals) {
            pose.normal().getToAddress(address + NORMALS_AT);
            MemoryUtil.memPutInt(address + TRUSTED_AT, 1);

            return;
        }

        int[] packed = normals == null ? NormalCache.selectAll(pose) : NormalCache.packAll(pose, normals);

        for (int direction = 0; direction < CubeVertices.FACES; direction ++)
            VertexBytes.putPaddedNormal(address + NORMALS_AT + direction * 4L, packed[direction]);

        MemoryUtil.memPutInt(address + TRUSTED_AT, 0);
    }

    public static void readNormals(long address, int[] normals) {
        if (MemoryUtil.memGetInt(address + TRUSTED_AT) == 0) {
            for (int direction = 0; direction < CubeVertices.FACES; direction ++)
                normals[direction] = MemoryUtil.memGetInt(address + NORMALS_AT + direction * 4L);

            return;
        }

        for (int axis = 0; axis < 3; axis ++) {
            long  row = address + NORMALS_AT + 12L * AXIS_ROWS[axis];
            float x   = MemoryUtil.memGetFloat(row);
            float y   = MemoryUtil.memGetFloat(row + 4L);
            float z   = MemoryUtil.memGetFloat(row + 8L);

            normals[axis * 2]     = VertexBytes.packNormal(-x, -y, -z);
            normals[axis * 2 + 1] = VertexBytes.packNormal(x, y, z);
        }
    }

    private static void flushPart(GpuCubeDraw draw) {
        if (partRefs == 0)
            return;

        draw.txoptimizations$addRefs(GpuCubeDraw.CUBES, partFirstRef, partRefs, partRawVertices);
        partRefs = 0;
    }

    private static @Nullable GpuCubeDraw acceptingDraw(VertexConsumer builder) {
        if (!NormalCache.usable() || builder.getClass() != BufferBuilder.class)
            return null;

        GpuCubeDraw draw = ((GpuCubeBuilder) builder).txoptimizations$cubeDraw();

        return draw != null && draw.txoptimizations$acceptsCubes() ? draw : null;
    }

    private static void putCorner(int corner, Vector3fc position, long packedUv) {
        QUAD[corner * 3]          = position.x();
        QUAD[corner * 3 + 1]      = position.y();
        QUAD[corner * 3 + 2]      = position.z();
        QUAD[12 + corner * 2]     = UVPair.unpackU(packedUv);
        QUAD[12 + corner * 2 + 1] = UVPair.unpackV(packedUv);
    }

    private static boolean isEligible(@Nullable RenderPipeline pipeline) {
        return pipeline != null && cubeVariant(pipeline) != null;
    }

    private static @Nullable RenderPipeline cubeVariant(RenderPipeline vanilla) {
        GpuCubePipeline cached = (GpuCubePipeline) vanilla;

        if (cached.txoptimizations$cubeGeneration() != shaderGeneration)
            cached.txoptimizations$setCubeVariant(shaderGeneration, eligibleVariant(vanilla));

        return cached.txoptimizations$cubeVariant();
    }

    private static @Nullable RenderPipeline eligibleVariant(RenderPipeline vanilla) {
        return PATCHED.contains(vanilla.getShaders().get(ShaderType.VERTEX)) && hasCubeInputs(vanilla) ? cubePipeline(vanilla) : null;
    }

    private static boolean hasCubeInputs(RenderPipeline vanilla) {
        if (vanilla.getShaderDefines().flags().contains(GLINT_SPECIAL) || vanilla.getPrimitiveTopology() != PrimitiveTopology.QUADS || vanilla.getVertexFormatBinding(0) != DefaultVertexFormat.ENTITY)
            return false;

        List<VertexFormat> bindings = vanilla.getVertexFormatBindings();

        for (int slot = 1; slot < bindings.size(); slot ++) {
            if (bindings.get(slot) != null)
                return false;
        }

        return true;
    }

    private static synchronized RenderPipeline cubePipeline(RenderPipeline vanilla) {
        GpuCubePipeline cached   = (GpuCubePipeline) vanilla;
        RenderPipeline  pipeline = cached.txoptimizations$cubePipeline();

        if (pipeline == null) {
            pipeline = variantOf(vanilla, vanilla.getVertexFormatBindings().size());
            cached.txoptimizations$setCubePipeline(pipeline);
        }

        return pipeline;
    }

    private static RenderPipeline variantOf(RenderPipeline vanilla, int slots) {
        ColorTargetState[]    targets = vanilla.getColorTargetStates().toArray(new ColorTargetState[0]);
        List<BindGroupLayout> layouts = new ArrayList<>(vanilla.getBindGroupLayouts());

        layouts.add(LAYOUT);

        RenderPipeline.Snippet copy = new RenderPipeline.Snippet(vanilla.getShaders(), Optional.of(vanilla.getShaderDefines()), Optional.of(layouts), targets, targets.length, Optional.ofNullable(vanilla.getDepthStencilState()), Optional.of(vanilla.getPolygonMode()), Optional.of(vanilla.isCull()), new VertexFormat[slots], Optional.of(vanilla.getPrimitiveTopology()), vanilla.pushConstantSize());

        return RenderPipeline.builder(copy).withLocation(Identifier.fromNamespaceAndPath("txoptimizations", vanilla.getLocation().getPath() + "_gpu_cubes")).withShaderDefine(DEFINE).build();
    }

    private static void refreshShaders() {
        PipelineCache cache = RenderSystemPipelineCacheAccessor.txoptimizations$currentPipelineCache();

        if (cache == null)
            throw new IllegalStateException("Entity models are drawn before any shaders were loaded");

        if (cache == checkedCache)
            return;

        if (!RenderSystem.getDevice().getDeviceInfo().features().nonZeroFirstInstance())
            throw new IllegalStateException("TxOptimizations needs GPU support for a non-zero first instance to draw item quads on the GPU");

        reloaded     = reloaded || checkedCache != null;
        checkedCache = cache;
        PATCHED.clear();
        markPatched(cache, ENTITY_SHADER);
        markPatched(cache, ITEM_SHADER);
        shaderGeneration ++;
    }

    private static void markPatched(PipelineCache cache, Identifier shader) {
        if (isPatched(((PipelineCacheAccessor) cache).txoptimizations$shaderSource(), shader))
            PATCHED.add(shader);
    }

    private static boolean isPatched(ShaderSource shaders, Identifier shader) {
        String source = shaders.getShader(shader, ShaderType.VERTEX);

        return source != null && source.contains(MARKER);
    }

    private static String loader() {
        return "uniform samplerBuffer TxCubeStatic;\n"
            + "uniform samplerBuffer TxPoseMatrix;\n"
            + "uniform usamplerBuffer TxPoseInfo;\n"
            + "uniform isamplerBuffer TxPoseCoords;\n"
            + "uniform samplerBuffer TxPoseColor;\n"
            + "uniform samplerBuffer TxPoseNormal;\n"
            + "uniform usamplerBuffer TxCubeRefs;\n"
            + "const int TX_PLAIN[24] = int[](5, 4, 0, 1, 3, 2, 6, 7, 0, 4, 6, 2, 1, 0, 2, 3, 5, 1, 3, 7, 4, 5, 7, 6);\n"
            + "const int TX_MIRRORED[24] = int[](1, 0, 4, 5, 7, 6, 2, 3, 2, 6, 4, 0, 3, 2, 0, 1, 7, 3, 1, 5, 6, 7, 5, 4);\n"
            + "const int TX_PLAIN_FACING[6] = int[](0, 1, 4, 2, 5, 3);\n"
            + "const int TX_MIRRORED_FACING[6] = int[](0, 1, 5, 2, 4, 3);\n"
            + "vec3 Position;\n"
            + "vec4 Color;\n"
            + "vec2 UV0;\n"
            + "ivec2 UV1;\n"
            + "ivec2 UV2;\n"
            + "vec3 Normal;\n"
            + "uint txNormalByte(float value) {\n"
            + "    precise float scaled = value * 127.0;\n"
            + "    int normal = value < -1.0 ? -127 : value > 1.0 ? 127 : int(scaled);\n"
            + "    return uint(normal) & 255u;\n"
            + "}\n"
            + "vec3 txFaceNormal(int pose, int facing) {\n"
            + "    if (texelFetch(TxPoseInfo, pose * 8 + 7).y == 0u) {\n"
            + "        return texelFetch(TxPoseNormal, pose * 32 + 20 + facing).xyz;\n"
            + "    }\n"
            + "    vec4 n0 = texelFetch(TxPoseMatrix, pose * 8 + 5);\n"
            + "    vec4 n1 = texelFetch(TxPoseMatrix, pose * 8 + 6);\n"
            + "    vec4 n2 = texelFetch(TxPoseMatrix, pose * 8 + 7);\n"
            + "    vec3 row = facing < 2 ? vec3(n0.w, n1.x, n1.y) : facing < 4 ? vec3(n1.z, n1.w, n2.x) : n0.xyz;\n"
            + "    vec3 normal = (facing & 1) == 0 ? -row : row;\n"
            + "    return unpackSnorm4x8(txNormalByte(normal.x) | txNormalByte(normal.y) << 8 | txNormalByte(normal.z) << 16).xyz;\n"
            + "}\n"
            + "float txShape(int cube, int value) {\n"
            + "    return texelFetch(TxCubeStatic, cube * 14 + (value >> 2))[value & 3];\n"
            + "}\n"
            + "void txLoadCube() {\n"
            + "    int pose;\n"
            + "    int facing;\n"
            + "    float x;\n"
            + "    float y;\n"
            + "    float z;\n"
            + "    if ((gl_InstanceIndex & " + QUAD_INSTANCE + ") != 0) {\n"
            + "        int corner = gl_VertexIndex & 3;\n"
            + "        uvec2 ref = texelFetch(TxCubeRefs, gl_VertexIndex >> 2).xy;\n"
            + "        int quad = int(ref.x);\n"
            + "        pose = int(ref.y) + (gl_InstanceIndex >> " + POSE_BASE_SHIFT + ");\n"
            + "        x = txShape(quad, corner * 3);\n"
            + "        y = txShape(quad, corner * 3 + 1);\n"
            + "        z = txShape(quad, corner * 3 + 2);\n"
            + "        UV0 = vec2(txShape(quad, 12 + corner * 2), txShape(quad, 13 + corner * 2));\n"
            + "        facing = int(txShape(quad, " + (QUAD_FLOATS - 1) + "));\n"
            + "    } else {\n"
            + "        int cubeVertex = gl_VertexIndex / 24;\n"
            + "        int slot = gl_VertexIndex - cubeVertex * 24;\n"
            + "        uvec2 ref = texelFetch(TxCubeRefs, cubeVertex).xy;\n"
            + "        int cube = int(ref.x);\n"
            + "        pose = int(ref.y) + (gl_InstanceIndex >> " + POSE_BASE_SHIFT + ");\n"
            + "        bool mirrored = txShape(cube, 0) != 0.0;\n"
            + "        int corner = mirrored ? TX_MIRRORED[slot] : TX_PLAIN[slot];\n"
            + "        x = txShape(cube, (corner & 1) == 0 ? 1 : 4);\n"
            + "        y = txShape(cube, (corner & 2) == 0 ? 2 : 5);\n"
            + "        z = txShape(cube, (corner & 4) == 0 ? 3 : 6);\n"
            + "        UV0 = vec2(txShape(cube, 7 + slot * 2), txShape(cube, 8 + slot * 2));\n"
            + "        facing = mirrored ? TX_MIRRORED_FACING[slot >> 2] : TX_PLAIN_FACING[slot >> 2];\n"
            + "    }\n"
            + "    uint properties = texelFetch(TxPoseInfo, pose * 8 + 4).x;\n"
            + "    vec4 c0 = texelFetch(TxPoseMatrix, pose * 8);\n"
            + "    vec4 c1 = texelFetch(TxPoseMatrix, pose * 8 + 1);\n"
            + "    vec4 c2 = texelFetch(TxPoseMatrix, pose * 8 + 2);\n"
            + "    vec4 c3 = texelFetch(TxPoseMatrix, pose * 8 + 3);\n"
            + "    precise vec3 position;\n"
            + "    if ((properties & " + Matrix4fc.PROPERTY_IDENTITY + "u) != 0u) {\n"
            + "        position = vec3(x, y, z);\n"
            + "    } else if ((properties & " + Matrix4fc.PROPERTY_TRANSLATION + "u) != 0u) {\n"
            + "        position = vec3(x + c3.x, y + c3.y, z + c3.z);\n"
            + "    } else {\n"
            + "        position = vec3(c0.x * x + (c1.x * y + (c2.x * z + c3.x)), c0.y * x + (c1.y * y + (c2.y * z + c3.y)), c0.z * x + (c1.z * y + (c2.z * z + c3.z)));\n"
            + "    }\n"
            + "    Position = position;\n"
            + "    UV1 = texelFetch(TxPoseCoords, pose * 32 + 17).xy;\n"
            + "    UV2 = texelFetch(TxPoseCoords, pose * 32 + 18).xy;\n"
            + "    Color = texelFetch(TxPoseColor, pose * 32 + 19);\n"
            + "    Normal = txFaceNormal(pose, facing);\n"
            + "}\n";
    }
}
