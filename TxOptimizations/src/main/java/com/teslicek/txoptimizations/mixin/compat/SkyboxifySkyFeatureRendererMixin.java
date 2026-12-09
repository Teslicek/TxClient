package com.teslicek.txoptimizations.mixin.compat;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txoptimizations.SkyboxifyHandOff;
import java.util.List;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "btw.lowercase.skyboxify.skybox.renderer.SkyFeatureRenderer", remap = false)
public abstract class SkyboxifySkyFeatureRendererMixin {

    @ModifyExpressionValue(method = "endFrame", at = @At(value = "FIELD", target = "Lbtw/lowercase/skyboxify/skybox/renderer/SkyFeatureRenderer;submits:Ljava/util/List;", opcode = Opcodes.GETFIELD), require = 2)
    private List<Object> txoptimizations$renderedSubmits(List<Object> submits) {
        return ((SkyboxifyHandOff.Submits) (Object) this).txoptimizations$rendering();
    }
}
