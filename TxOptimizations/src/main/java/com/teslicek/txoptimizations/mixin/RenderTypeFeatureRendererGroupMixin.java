package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.teslicek.txoptimizations.DrawScratch;
import com.teslicek.txoptimizations.DrawScratchHolder;
import com.teslicek.txoptimizations.FixedTransformType;
import com.teslicek.txoptimizations.GpuCubeDraw;
import com.teslicek.txoptimizations.OutlineDraw;
import com.teslicek.txoptimizations.OutlineDrawGroup;
import com.teslicek.txoptimizations.ParallelFeatures;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.rendertype.PreparedRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.client.renderer.feature.RenderTypeFeatureRenderer$Group")
public abstract class RenderTypeFeatureRendererGroupMixin implements OutlineDrawGroup {

    @Redirect(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/rendertype/RenderType;prepare()Lnet/minecraft/client/renderer/rendertype/PreparedRenderType;"))
    private PreparedRenderType txoptimizations$prepareLocked(RenderType renderType) {
        return ParallelFeatures.prepare(renderType);
    }

    @Redirect(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;getProjectionType()Lcom/mojang/blaze3d/ProjectionType;"))
    private ProjectionType txoptimizations$projectionType() {
        return ParallelFeatures.projectionType();
    }

    @Inject(method = "getOrAddDraw", at = @At("RETURN"))
    private void txoptimizations$tagRenderType(CallbackInfoReturnable<StagedVertexBuffer.Draw> cir, @Local PreparedRenderType prepared) {
        ((GpuCubeDraw) cir.getReturnValue()).txoptimizations$setPrepared(prepared);
    }

    @Shadow
    @Final
    private List<StagedVertexBuffer.Draw> draws;

    @Shadow
    @Final
    private List<PreparedRenderType> drawRenderTypes;

    @Override
    public List<StagedVertexBuffer.Draw> txoptimizations$draws() {
        return this.draws;
    }

    @Override
    public List<PreparedRenderType> txoptimizations$drawRenderTypes() {
        return this.drawRenderTypes;
    }

    @ModifyExpressionValue(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/StagedVertexBuffer;appendDraw(Lcom/mojang/renderpearl/api/vertex/VertexFormat;Lcom/mojang/renderpearl/api/pipeline/PrimitiveTopology;Lcom/mojang/blaze3d/vertex/VertexSorting;)Lnet/minecraft/client/renderer/StagedVertexBuffer$Draw;"))
    private StagedVertexBuffer.Draw txoptimizations$trackOutlineDraw(StagedVertexBuffer.Draw draw, @Local(argsOnly = true) RenderType renderType) {
        if (renderType.isOutline() && renderType.format() == DefaultVertexFormat.POSITION_TEX_COLOR)
            ((OutlineDraw) draw).txoptimizations$trackOutline();

        return draw;
    }

    @Unique
    private static final int LINEAR_SEARCH_LIMIT = 8;

    @Shadow
    @Final
    private StagedVertexBuffer stagedBuffer;

    @Shadow
    @Final
    private boolean canReorder;

    @Redirect(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;indexOf(Ljava/lang/Object;)I"))
    private int txoptimizations$findIndexed(List<PreparedRenderType> list, Object type) {
        DrawScratch scratch = this.txoptimizations$scratch();

        if (scratch.indexed())
            return scratch.position((PreparedRenderType) type);

        for (int position = 0; position < list.size(); position ++) {
            if (list.get(position).equals(type))
                return position;
        }

        return DrawScratch.NOT_FOUND;
    }

    @Redirect(method = "getOrAddDraw", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 1))
    private boolean txoptimizations$indexAdded(List<PreparedRenderType> list, Object type) {
        if (!this.canReorder)
            return list.add((PreparedRenderType) type);

        boolean     added   = list.add((PreparedRenderType) type);
        DrawScratch scratch = this.txoptimizations$scratch();

        if (scratch.indexed())
            scratch.addIndex((PreparedRenderType) type, list.size() - 1);
        else if (list.size() > LINEAR_SEARCH_LIMIT)
            scratch.index(list);

        return added;
    }

    @WrapOperation(method = "getVertexBuilder", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/feature/RenderTypeFeatureRenderer$Group;getOrAddDraw(Lnet/minecraft/client/renderer/rendertype/RenderType;)Lnet/minecraft/client/renderer/StagedVertexBuffer$Draw;"), require = 1)
    private StagedVertexBuffer.Draw txoptimizations$reuseDrawByType(@Coerce Object group, RenderType renderType, Operation<StagedVertexBuffer.Draw> original) {
        if (!this.canReorder || !renderType.canConsolidateConsecutiveGeometry() || !((FixedTransformType) renderType).txoptimizations$fixedTransform())
            return original.call(group, renderType);

        DrawScratch             scratch = this.txoptimizations$scratch();
        StagedVertexBuffer.Draw draw    = scratch.draw(renderType);

        if (draw != null)
            return draw;

        draw = original.call(group, renderType);
        scratch.putDraw(renderType, draw);

        return draw;
    }

    @Unique
    private DrawScratch txoptimizations$scratch() {
        DrawScratch scratch = ((DrawScratchHolder) this.stagedBuffer).txoptimizations$drawScratch();

        scratch.claim(this);

        return scratch;
    }
}
