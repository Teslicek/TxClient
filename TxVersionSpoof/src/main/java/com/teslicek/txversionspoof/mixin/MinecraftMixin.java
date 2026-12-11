package com.teslicek.txversionspoof.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txversionspoof.VersionSpoof;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow
    public @Nullable ClientLevel level;

    @Shadow
    public abstract @Nullable ClientPacketListener getConnection();

    @WrapOperation(method = "pauseGame", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;cancelUsingItem()V"))
    private void txversionspoof$keepLegacyItemUse(LocalPlayer player, Operation<Void> original) {
        if (!VersionSpoof.active(this.getConnection().getConnection()))
            original.call(player);
    }

    @WrapOperation(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;continueDestroyBlock(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean txversionspoof$legacyBreakingParticles(MultiPlayerGameMode gameMode, BlockPos pos, Direction direction, Operation<Boolean> original) {
        boolean continued = original.call(gameMode, pos, direction);

        if (continued && VersionSpoof.active(this.getConnection().getConnection()))
            this.level.addBreakingBlockEffects(pos, direction, false);

        return continued;
    }
}
