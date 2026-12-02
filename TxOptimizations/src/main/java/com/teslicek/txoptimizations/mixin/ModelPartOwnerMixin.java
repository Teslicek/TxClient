package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ModelPartOwner;
import com.teslicek.txoptimizations.SplitModel;
import java.util.List;
import java.util.Map;
import net.minecraft.client.model.geom.ModelPart;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelPart.class)
public abstract class ModelPartOwnerMixin implements ModelPartOwner {

    @Shadow
    @Final
    private Map<String, ModelPart> children;

    @Unique
    private @Nullable Object txoptimizations$owner;

    @Unique
    private boolean txoptimizations$parented;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$parentChildren(List<ModelPart.Cube> cubes, Map<String, ModelPart> children, CallbackInfo ci) {
        if (this.children.isEmpty())
            return;

        for (ModelPart child : this.children.values())
            ((ModelPartOwner) (Object) child).txoptimizations$markParented();

        SplitModel.OWNERSHIP.incrementAndGet();
    }

    @Override
    public @Nullable Object txoptimizations$owner() {
        return this.txoptimizations$owner;
    }

    @Override
    public void txoptimizations$claim(Object model) {
        Object owner = this.txoptimizations$owner;

        this.txoptimizations$owner = owner == null || owner == model ? model : ModelPartOwner.SHARED;
    }

    @Override
    public boolean txoptimizations$parented() {
        return this.txoptimizations$parented;
    }

    @Override
    public void txoptimizations$markParented() {
        this.txoptimizations$parented = true;
    }
}
