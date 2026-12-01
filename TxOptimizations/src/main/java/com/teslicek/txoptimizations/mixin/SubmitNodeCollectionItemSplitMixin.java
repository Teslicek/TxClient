package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ItemQuadSplits;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollection;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(SubmitNodeCollection.class)
public abstract class SubmitNodeCollectionItemSplitMixin {

    @Redirect(method = "submitItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/geometry/ItemQuads;translucent()Ljava/util/List;"), require = 2)
    private List<BakedQuad> txoptimizations$translucent(ItemQuads quads) {
        return ItemQuadSplits.translucent(quads);
    }

    @Redirect(method = "submitItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/geometry/ItemQuads;solid()Ljava/util/List;"), require = 2)
    private List<BakedQuad> txoptimizations$solid(ItemQuads quads) {
        return ItemQuadSplits.solid(quads);
    }

    @Redirect(method = "submitItem", at = @At(value = "INVOKE", target = "Ljava/util/List;isEmpty()Z"), require = 2)
    private boolean txoptimizations$isEmpty(List<?> list) {
        return ItemQuadSplits.isEmpty(list);
    }
}
