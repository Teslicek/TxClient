package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.teslicek.txoptimizations.BakedQuadVertices;
import com.teslicek.txoptimizations.DirectVertexBuffer;
import com.teslicek.txoptimizations.GpuCube;
import com.teslicek.txoptimizations.GpuCubeBatch;
import com.teslicek.txoptimizations.GpuCubeDraw;
import com.teslicek.txoptimizations.GpuCubes;
import com.teslicek.txoptimizations.ItemShapes;
import com.teslicek.txoptimizations.NormalCache;
import com.teslicek.txoptimizations.SubmitTouch;
import java.util.List;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.ItemFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = ItemFeatureRenderer.class, priority = 999)
public abstract class ItemFeatureQuadLoopMixin {

    @Shadow
    @Final
    private QuadInstance quadInstance;

    @Shadow
    private static PoseStack.Pose computeFoilDecalPose(ItemDisplayContext type, PoseStack.Pose pose) {
        throw new AssertionError();
    }

    @Shadow
    private static int getLayerColorSafe(int[] tintLayers, BakedQuad.MaterialInfo material) {
        throw new AssertionError();
    }

    @Shadow
    private static int getLayerColorSafe(int[] tintLayers, int tintIndex) {
        throw new AssertionError();
    }

    @Shadow
    private void prepareSubmit(ItemFeatureRenderer.Submit submit) {
        throw new AssertionError();
    }

    @Overwrite
    protected void buildGroup(FeatureFrameContext context, List<ItemFeatureRenderer.Submit> submits) {
        int size = submits.size();
        int sum  = 0;

        for (int index = 0; index < size; index ++) {
            sum += SubmitTouch.item(submits, index);
            this.prepareSubmit(submits.get(index));
        }

        SubmitTouch.publish(sum);
    }

    @Overwrite
    private void prepareMainSubmit(ItemFeatureRenderer.Submit submit) {
        this.quadInstance.setLightCoords(submit.lightCoords());
        this.quadInstance.setOverlayCoords(submit.overlayCoords());

        int done = this.txoptimizations$putSegments(submit);

        if (done == submit.quads().size())
            return;

        ItemStackRenderState.FoilType foilType      = submit.foilType();
        boolean                       special       = foilType == ItemStackRenderState.FoilType.SPECIAL;
        PoseStack.Pose                pose          = submit.pose();
        PoseStack.Pose                foilDecalPose = special ? computeFoilDecalPose(submit.displayContext(), pose) : null;
        boolean                       normalChosen  = !special && NormalCache.usable();
        List<BakedQuad>               quads         = submit.quads();
        int                           count         = quads.size();
        RenderType                    lastType      = null;
        VertexConsumer                builder       = null;
        boolean                       consolidates  = false;
        int                           index         = done;

        if (normalChosen)
            NormalCache.select(pose);

        while (index < count) {
            BakedQuad              quad       = quads.get(index);
            BakedQuad.MaterialInfo material   = quad.materialInfo();
            RenderType             renderType = txoptimizations$renderType(material, foilType);

            if (renderType != lastType || !consolidates) {
                builder      = ((ItemFeatureRenderer) (Object) this).getVertexBuilder(renderType);
                lastType     = renderType;
                consolidates = renderType.canConsolidateConsecutiveGeometry();
            }

            int written = normalChosen && consolidates ? this.txoptimizations$putRun(builder, submit, index, renderType) : 0;

            if (written > 0) {
                index += written;
                continue;
            }

            this.quadInstance.setColor(getLayerColorSafe(submit.tintLayers(), material));

            if (special)
                builder.putBakedQuadWithGlint(pose, quad, this.quadInstance, foilDecalPose);
            else
                builder.putBakedQuad(pose, quad, this.quadInstance);

            index ++;
        }
    }

    @Unique
    private int txoptimizations$putSegments(ItemFeatureRenderer.Submit submit) {
        ItemStackRenderState.FoilType foilType = submit.foilType();

        if (foilType == ItemStackRenderState.FoilType.SPECIAL || submit.displayContext() == ItemDisplayContext.GUI || !NormalCache.usable())
            return 0;

        ItemShapes   memo        = ItemShapes.of(submit.quads());
        RenderType[] renderTypes = foilType == ItemStackRenderState.FoilType.NONE ? memo.renderTypes() : memo.glintRenderTypes();
        int[]        starts      = memo.starts();
        int          segment     = 0;

        while (segment < renderTypes.length) {
            RenderType renderType = renderTypes[segment];

            if (!renderType.canConsolidateConsecutiveGeometry())
                break;

            VertexConsumer builder = ((ItemFeatureRenderer) (Object) this).getVertexBuilder(renderType);

            if (!(builder instanceof DirectVertexBuffer direct) || direct.txoptimizations$format() != DefaultVertexFormat.ENTITY)
                break;

            GpuCubeDraw draw = GpuCubes.beginItem(builder, submit.overlayCoords());

            if (draw == null)
                break;

            GpuCubeBatch batch       = draw.txoptimizations$batch();
            int          rawVertices = draw.txoptimizations$rawVertices() + direct.txoptimizations$vertexCount();
            int          from        = starts[segment];
            int          firstRef    = -1;

            do {
                int slot = GpuCubes.itemPose(batch, submit.pose(), getLayerColorSafe(submit.tintLayers(), memo.tints()[segment]), LightCoordsUtil.lightCoordsWithEmission(submit.lightCoords(), memo.emissions()[segment]));
                int ref  = batch.addRefs(memo.shapes(), starts[segment], starts[segment + 1], slot);

                if (firstRef < 0)
                    firstRef = ref;

                segment ++;
            } while (segment < renderTypes.length && renderTypes[segment] == renderType);

            draw.txoptimizations$addRefs(GpuCubeDraw.QUADS, firstRef, starts[segment] - from, rawVertices);
        }

        return starts[segment];
    }

    @Unique
    private int txoptimizations$putRun(VertexConsumer builder, ItemFeatureRenderer.Submit submit, int from, RenderType renderType) {
        if (!(builder instanceof DirectVertexBuffer direct) || direct.txoptimizations$format() != DefaultVertexFormat.ENTITY)
            return 0;

        List<BakedQuad>               quads    = submit.quads();
        ItemStackRenderState.FoilType foilType = submit.foilType();
        GpuCubeDraw                   draw     = submit.displayContext() == ItemDisplayContext.GUI ? null : GpuCubes.beginItem(builder, submit.overlayCoords());

        int end = from + 1;

        while (end < quads.size() && txoptimizations$renderType(quads.get(end).materialInfo(), foilType) == renderType)
            end ++;

        if (draw == null)
            return this.txoptimizations$putEntityRun(direct, submit, from, end);

        PoseStack.Pose         pose         = submit.pose();
        GpuCubeBatch           batch        = draw.txoptimizations$batch();
        int                    rawVertices  = draw.txoptimizations$rawVertices() + direct.txoptimizations$vertexCount();
        BakedQuad.MaterialInfo lastMaterial = null;
        int                    slot         = 0;
        int                    firstRef     = -1;

        for (int index = from; index < end; index ++) {
            BakedQuad              quad     = quads.get(index);
            BakedQuad.MaterialInfo material = quad.materialInfo();

            if (material != lastMaterial) {
                slot         = GpuCubes.itemPose(batch, pose, getLayerColorSafe(submit.tintLayers(), material), LightCoordsUtil.lightCoordsWithEmission(submit.lightCoords(), material.lightEmission()));
                lastMaterial = material;
            }

            int ref = batch.addRef(((GpuCube) (Object) quad).txoptimizations$gpuIndex(), slot);

            if (firstRef < 0)
                firstRef = ref;
        }

        draw.txoptimizations$addRefs(GpuCubeDraw.QUADS, firstRef, end - from, rawVertices);

        return end - from;
    }

    @Unique
    private int txoptimizations$putEntityRun(DirectVertexBuffer direct, ItemFeatureRenderer.Submit submit, int from, int end) {
        List<BakedQuad> quads   = submit.quads();
        long            pointer = direct.txoptimizations$tryReserveVertices(DefaultVertexFormat.ENTITY, (end - from) * BakedQuadVertices.VERTICES);

        if (pointer == MemoryUtil.NULL)
            return 0;

        PoseStack.Pose pose   = submit.pose();
        int            stride = DefaultVertexFormat.ENTITY.getVertexSize();

        for (int index = from; index < end; index ++) {
            BakedQuad quad = quads.get(index);

            this.quadInstance.setColor(getLayerColorSafe(submit.tintLayers(), quad.materialInfo()));
            BakedQuadVertices.putEntity(pointer, stride, pose, quad, this.quadInstance, NormalCache.packed(pose, quad.direction()));
            pointer += (long) BakedQuadVertices.VERTICES * stride;
        }

        return end - from;
    }

    @Overwrite
    private void prepareOutlineSubmit(ItemFeatureRenderer.Submit submit) {
        List<BakedQuad> quads = submit.quads();
        int             count = quads.size();

        for (int index = 0; index < count; index ++) {
            BakedQuad  quad       = quads.get(index);
            RenderType renderType = quad.materialInfo().itemRenderType().outline().orElse(null);

            if (renderType == null)
                continue;

            this.quadInstance.setColor(submit.outlineColor());
            ((ItemFeatureRenderer) (Object) this).getVertexBuilder(renderType).putBakedQuad(submit.pose(), quad, this.quadInstance);
        }
    }

    @Unique
    private static RenderType txoptimizations$renderType(BakedQuad.MaterialInfo material, ItemStackRenderState.FoilType foilType) {
        if (foilType == ItemStackRenderState.FoilType.NONE)
            return material.itemRenderType();

        if (foilType == ItemStackRenderState.FoilType.STANDARD)
            return material.itemGlintRenderType();

        if (foilType == ItemStackRenderState.FoilType.SPECIAL)
            return material.itemGlintSpecialRenderType();

        throw new IllegalStateException("Unknown item foil type " + foilType);
    }
}
