package com.teslicek.txmovementfix.mixin;

import com.teslicek.txmovementfix.KnockbackRecorder;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeKnockbackMixin {

    @Inject(method = "attack", at = @At("HEAD"))
    private void txmovementfix$recordAttack(Player player, Entity target, CallbackInfo ci) {
        LocalPlayer localPlayer = (LocalPlayer) player;

        KnockbackRecorder.onAttack(localPlayer, target, ((LocalPlayerSprintAccessor) localPlayer).txmovementfix$wasSprinting());
    }
}
