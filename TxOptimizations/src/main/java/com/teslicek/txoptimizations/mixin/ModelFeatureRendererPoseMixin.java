package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.teslicek.txoptimizations.ModelPartTree;
import com.teslicek.txoptimizations.ModelReplay;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.SubmitTouch;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererPoseMixin {

    @Overwrite
    protected void buildGroup(FeatureFrameContext context, List<ModelFeatureRenderer.Submit<?>> submits) {
        int size = submits.size();
        int sum  = 0;

        for (int index = 0; index < size; index ++) {
            sum += SubmitTouch.model(submits, index);
            this.prepareModel(submits.get(index));
        }

        SubmitTouch.publish(sum);
    }

    @Overwrite
    private <S> void prepareModel(ModelFeatureRenderer.Submit<S> submit) {
        VertexConsumer buffer = ((ModelFeatureRenderer) (Object) this).getVertexBuilder(submit.renderType());

        if (submit.sheetedDecalPose() != null)
            buffer = new SheetedDecalTextureGenerator(buffer, submit.sheetedDecalPose(), 1.0F);
        else if (submit.uvMapping() != null)
            buffer = submit.uvMapping().wrap(buffer);

        Model<? super S> model   = submit.model();
        boolean          replays = RenderThreadStack.isOwner();

        if (replays && ModelReplay.replay(model, submit.state(), submit.pose(), buffer, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor()))
            return;

        if (replays)
            ModelReplay.begin(model, submit.state(), submit.pose(), buffer, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());

        model.setupAnim(submit.state());

        ((ModelPartTree) (Object) model.root()).txoptimizations$renderFrom(submit.pose(), buffer, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());

        if (replays)
            ModelReplay.end();
    }
}
