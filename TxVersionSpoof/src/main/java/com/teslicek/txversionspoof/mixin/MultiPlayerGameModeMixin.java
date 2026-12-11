package com.teslicek.txversionspoof.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txversionspoof.VersionSpoof;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {

    @Unique
    private static final int HIT_SOUND_INTERVAL = 4;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private ClientPacketListener connection;

    @Unique
    private int txversionspoof$destroyTicks;

    @WrapOperation(method = "lambda$startDestroyBlock$1", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;addBreakingBlockEffects(Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;Z)V"))
    private void txversionspoof$noStartEffect(ClientLevel level, BlockPos pos, Direction direction, boolean playSound, Operation<Void> original) {
        this.txversionspoof$destroyTicks = 0;

        if (!VersionSpoof.active(this.connection.getConnection()))
            original.call(level, pos, direction, playSound);
    }

    @Inject(method = "continueDestroyBlock", at = @At(value = "FIELD", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;destroyProgress:F", opcode = Opcodes.PUTFIELD, ordinal = 0, shift = At.Shift.AFTER))
    private void txversionspoof$legacyHitSound(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        if (this.txversionspoof$destroyTicks % HIT_SOUND_INTERVAL == 0 && VersionSpoof.active(this.connection.getConnection()))
            ((ClientLevelInvoker) this.minecraft.level).txversionspoof$playBreakingSound(pos, this.minecraft.level.getBlockState(pos));

        this.txversionspoof$destroyTicks ++;
    }

    @Inject(method = "continueDestroyBlock", at = @At(value = "FIELD", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;destroyProgress:F", opcode = Opcodes.PUTFIELD, ordinal = 1))
    private void txversionspoof$resetDestroyTicks(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> cir) {
        this.txversionspoof$destroyTicks = 0;
    }
}
