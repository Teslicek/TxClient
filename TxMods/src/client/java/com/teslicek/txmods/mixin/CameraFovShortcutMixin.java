package com.teslicek.txmods.mixin;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Camera.class)
public class CameraFovShortcutMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Redirect(
        method = "tickFov",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/AbstractClientPlayer;getFieldOfViewModifier(ZF)F"
        )
    )
    private float txmods$fastTickFovPlayerModifier(
        AbstractClientPlayer player,
        boolean firstPerson,
        float fovEffectScale
    ) {
        Options options = minecraft.options;

        if (fovEffectScale != 0.0f) {
            return player.getFieldOfViewModifier(firstPerson, fovEffectScale);
        }

        if (options.getCameraType().isFirstPerson() && txmods$isSpyglassScoping(player)) {
            return 0.1f;
        }

        return 1.0f;
    }

    private static boolean txmods$isSpyglassScoping(AbstractClientPlayer player) {
        return player.isUsingItem() && player.getUseItem().is(Items.SPYGLASS);
    }
}
