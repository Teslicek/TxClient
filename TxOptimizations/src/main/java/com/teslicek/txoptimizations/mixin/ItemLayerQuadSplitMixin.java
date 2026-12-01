package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txoptimizations.ItemQuadSplit;
import com.teslicek.txoptimizations.ItemQuadSplits;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.world.item.ItemDisplayContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ItemStackRenderState.LayerRenderState.class)
public abstract class ItemLayerQuadSplitMixin implements ItemQuadSplit {

    @Shadow
    private ItemQuads quads;

    @Unique
    private ItemQuads txoptimizations$splitFor;

    @Unique
    private List<BakedQuad> txoptimizations$translucent;

    @Unique
    private List<BakedQuad> txoptimizations$solid;

    @Unique
    private boolean txoptimizations$hasTranslucent;

    @Unique
    private boolean txoptimizations$hasSolid;

    @Override
    public ItemQuads txoptimizations$splitQuads() {
        return this.txoptimizations$splitFor;
    }

    @Override
    public List<BakedQuad> txoptimizations$translucent() {
        return this.txoptimizations$translucent;
    }

    @Override
    public List<BakedQuad> txoptimizations$solid() {
        return this.txoptimizations$solid;
    }

    @Override
    public boolean txoptimizations$hasTranslucent() {
        return this.txoptimizations$hasTranslucent;
    }

    @Override
    public boolean txoptimizations$hasSolid() {
        return this.txoptimizations$hasSolid;
    }

    @Redirect(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitItem(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/world/item/ItemDisplayContext;III[ILnet/minecraft/client/resources/model/geometry/ItemQuads;Lnet/minecraft/client/renderer/item/ItemStackRenderState$FoilType;)V"), require = 1)
    private void txoptimizations$submitWithSplit(SubmitNodeCollector collector, PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers, ItemQuads itemQuads, ItemStackRenderState.FoilType foilType) {
        if (this.txoptimizations$splitFor != itemQuads) {
            this.txoptimizations$translucent    = itemQuads.translucent();
            this.txoptimizations$solid          = itemQuads.solid();
            this.txoptimizations$hasTranslucent = !this.txoptimizations$translucent.isEmpty();
            this.txoptimizations$hasSolid       = !this.txoptimizations$solid.isEmpty();
            this.txoptimizations$splitFor       = itemQuads;
        }

        ItemQuadSplits.begin(this);

        try {
            collector.submitItem(poseStack, displayContext, lightCoords, overlayCoords, outlineColor, tintLayers, itemQuads, foilType);
        } finally {
            ItemQuadSplits.end();
        }
    }
}
