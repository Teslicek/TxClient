package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.teslicek.txoptimizations.GpuCubeBatch;
import com.teslicek.txoptimizations.GpuCubeDraw;
import com.teslicek.txoptimizations.GpuCubes;
import com.teslicek.txoptimizations.ModelPartTree;
import com.teslicek.txoptimizations.ModelReplay;
import com.teslicek.txoptimizations.ModelSplit;
import com.teslicek.txoptimizations.SubmitTouch;
import java.util.List;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.feature.FeatureFrameContext;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ModelFeatureRenderer.class)
public abstract class ModelFeatureRendererPoseMixin {

    @Overwrite
    protected void buildGroup(FeatureFrameContext context, List<ModelFeatureRenderer.Submit<?>> submits) {
        int size = submits.size();

        if (ModelSplit.splits(size)) {
            this.txoptimizations$buildSplit(context.stagedVertexBuffer(), submits);

            return;
        }

        int sum = 0;

        for (int index = 0; index < size; index ++) {
            sum += SubmitTouch.model(submits, index);
            this.prepareModel(submits.get(index));
        }

        SubmitTouch.publish(sum);
    }

    @Overwrite
    private <S> void prepareModel(ModelFeatureRenderer.Submit<S> submit) {
        this.txoptimizations$prepareModel(submit, ((ModelFeatureRenderer) (Object) this).getVertexBuilder(submit.renderType()));
    }

    @Unique
    private void txoptimizations$buildSplit(StagedVertexBuffer staged, List<ModelFeatureRenderer.Submit<?>> submits) {
        int size = submits.size();

        ModelSplit.begin(size);

        for (int index = 0; index < size; index ++) {
            ModelFeatureRenderer.Submit<?> submit = submits.get(index);

            ModelSplit.classify(index, submit, ((ModelFeatureRenderer) (Object) this).getVertexBuilder(submit.renderType()));
        }

        ModelSplit.start(staged, submits);

        int sum = 0;

        try {
            ModelSplit.recordOwn(submits);

            for (int index = 0; index < size; index ++) {
                VertexConsumer builder = staged.getVertexBuilder(ModelSplit.draw(index));

                if (ModelSplit.isRecorded(index)) {
                    ModelSplit.stitch(index, builder);
                    continue;
                }

                sum += SubmitTouch.model(submits, index);
                this.txoptimizations$prepareModel(submits.get(index), builder);
            }
        } finally {
            ModelSplit.finish(size);
        }

        SubmitTouch.publish(sum);
    }

    @Unique
    private <S> void txoptimizations$prepareModel(ModelFeatureRenderer.Submit<S> submit, VertexConsumer builder) {
        VertexConsumer buffer = builder;

        if (submit.sheetedDecalPose() != null)
            buffer = new SheetedDecalTextureGenerator(buffer, submit.sheetedDecalPose(), 1.0F);
        else if (submit.uvMapping() != null)
            buffer = submit.uvMapping().wrap(buffer);

        Model<? super S> model = submit.model();
        ModelPartTree    root  = (ModelPartTree) (Object) model.root();
        GpuCubeDraw      draw  = GpuCubes.modelDraw(buffer);

        if (draw == null) {
            model.setupAnim(submit.state());
            root.txoptimizations$renderFrom(submit.pose(), buffer, null, null, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());

            return;
        }

        GpuCubeBatch batch      = draw.txoptimizations$batch();
        int          generation = GpuCubes.generation();
        int          replayed   = ModelReplay.RENDER.replay(model, submit.state(), submit.pose(), batch, generation, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());

        if (replayed != ModelReplay.NONE) {
            if (replayed > 0)
                draw.txoptimizations$addRefs(GpuCubeDraw.CUBES, batch.refCount() - replayed, replayed, GpuCubes.rawVertices(draw, buffer));

            return;
        }

        ModelReplay.RENDER.begin(model, submit.state(), submit.pose(), batch, generation, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());
        model.setupAnim(submit.state());
        root.txoptimizations$renderFrom(submit.pose(), buffer, draw, ModelReplay.RENDER, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());
        ModelReplay.RENDER.end();
    }
}
