package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ModelPartOwner;
import com.teslicek.txoptimizations.ModelTwin;
import com.teslicek.txoptimizations.SplitModel;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Model.class)
public abstract class ModelClaimPartsMixin implements ModelTwin, SplitModel {

    @Shadow
    @Final
    private List<ModelPart> allParts;

    @Unique
    private @Nullable Model<?> txoptimizations$twin;

    @Unique
    private boolean txoptimizations$copy;

    @Unique
    private long txoptimizations$splitGroup;

    @Unique
    private int txoptimizations$splitSlot;

    @Unique
    private int txoptimizations$aloneVersion = -1;

    @Unique
    private boolean txoptimizations$alone;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$claimParts(ModelPart root, Function<Identifier, RenderType> renderType, CallbackInfo ci) {
        if (((Object) this).getClass() == Model.Simple.class)
            return;

        for (ModelPart part : this.allParts)
            ((ModelPartOwner) (Object) part).txoptimizations$claim(this);

        SplitModel.OWNERSHIP.incrementAndGet();
    }

    @Override
    public @Nullable Model<?> txoptimizations$twin() {
        return this.txoptimizations$twin;
    }

    @Override
    public boolean txoptimizations$isCopy() {
        return this.txoptimizations$copy;
    }

    @Override
    public void txoptimizations$setTwin(@Nullable Model<?> twin, boolean copy) {
        this.txoptimizations$twin = twin;
        this.txoptimizations$copy = copy;
    }

    @Override
    public long txoptimizations$splitGroup() {
        return this.txoptimizations$splitGroup;
    }

    @Override
    public int txoptimizations$splitSlot() {
        return this.txoptimizations$splitSlot;
    }

    @Override
    public void txoptimizations$setSplitSlot(long group, int slot) {
        this.txoptimizations$splitGroup = group;
        this.txoptimizations$splitSlot  = slot;
    }

    @Override
    public int txoptimizations$aloneVersion() {
        return this.txoptimizations$aloneVersion;
    }

    @Override
    public boolean txoptimizations$alone() {
        return this.txoptimizations$alone;
    }

    @Override
    public void txoptimizations$setAlone(int version, boolean alone) {
        this.txoptimizations$aloneVersion = version;
        this.txoptimizations$alone        = alone;
    }
}
