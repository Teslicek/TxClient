package com.teslicek.txoptimizations.mixin.compat;

import com.teslicek.txoptimizations.SkyboxifyHandOff;
import java.util.ArrayList;
import java.util.List;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "btw.lowercase.skyboxify.skybox.renderer.FeatureRenderer", remap = false)
public abstract class SkyboxifyFeatureRendererMixin implements SkyboxifyHandOff.Submits {

    @Shadow
    @Final
    protected List<Object> submits;

    @Unique
    private final List<Object> txoptimizations$rendering = new ArrayList<>();

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void txoptimizations$register(CallbackInfo ci) {
        SkyboxifyHandOff.register(this);
    }

    @Redirect(method = "endFrame", at = @At(value = "INVOKE", target = "Lbtw/lowercase/skyboxify/skybox/renderer/FeatureRenderer;clear()V"), require = 1)
    private void txoptimizations$clearRendered(@Coerce Object renderer) {
        this.txoptimizations$rendering.clear();
    }

    @Override
    public void txoptimizations$handOff() {
        this.txoptimizations$rendering.clear();
        this.txoptimizations$rendering.addAll(this.submits);
        this.submits.clear();
    }

    @Override
    public List<Object> txoptimizations$rendering() {
        return this.txoptimizations$rendering;
    }
}
