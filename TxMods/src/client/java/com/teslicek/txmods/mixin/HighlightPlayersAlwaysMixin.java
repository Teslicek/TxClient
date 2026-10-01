package com.teslicek.txmods.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class HighlightPlayersAlwaysMixin {

    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void txmods$highlightOutsideSpectator(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = (Minecraft) (Object) this;

        if (client.options == null)
            return;

        if (!client.options.keySpectatorOutlines.isDown())
            return;

        if (entity == client.player)
            return;

        if (entity.getType() != EntityTypes.PLAYER)
            return;

        cir.setReturnValue(true);
    }
}
