package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public class HighlightPlayersAlwaysMixin {

    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean txmods$highlightOutsideSpectator(boolean glowing, Entity entity) {
        if (glowing)
            return true;

        Minecraft client = (Minecraft) (Object) this;

        return entity != client.player && entity.getType() == EntityTypes.PLAYER && client.options.keySpectatorOutlines.isDown();
    }
}
