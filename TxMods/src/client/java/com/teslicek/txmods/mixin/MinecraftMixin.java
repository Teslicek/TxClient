package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.teslicek.txmods.ClientEvents;
import com.teslicek.txmods.ModResourcePack;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.freecam.Freecam;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.RepositorySource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean txmods$highlightOutsideSpectator(boolean glowing, Entity entity) {
        if (glowing)
            return true;

        Minecraft client = (Minecraft) (Object) this;

        if (!client.options.keySpectatorOutlines.isDown())
            return false;

        return TxModsConfig.enabled(Tweak.SPECTATOR_OUTLINES) && entity != client.player && entity.getType() == EntityTypes.PLAYER;
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void txmods$blockAttackInFreecam(CallbackInfoReturnable<Boolean> cir) {
        if (Freecam.isActive())
            cir.setReturnValue(false);
    }

    @Inject(method = "continueAttack(Z)V", at = @At("HEAD"), cancellable = true)
    private void txmods$blockContinueAttackInFreecam(boolean down, CallbackInfo ci) {
        if (Freecam.isActive())
            ci.cancel();
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void txmods$blockUseItemInFreecam(CallbackInfo ci) {
        if (Freecam.isActive())
            ci.cancel();
    }

    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void txmods$pauseInventoryActionsInFreecam(CallbackInfo ci) {
        if (!Freecam.isActive())
            return;

        Options options = ((Minecraft) (Object) this).options;
        txmods$drainClicks(options.keyInventory);
        txmods$drainClicks(options.keyDrop);
        txmods$drainClicks(options.keySwapOffhand);
        txmods$drainClicks(options.keyPickItem);
    }

    @Unique
    private static void txmods$drainClicks(KeyMapping key) {
        while (key.consumeClick()) {
        }
    }

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/PackRepository;<init>([Lnet/minecraft/server/packs/repository/RepositorySource;)V"))
    private RepositorySource[] txmods$addModResources(RepositorySource[] sources) {
        return ModResourcePack.withSource(sources);
    }

    @Inject(method = "run", at = @At("HEAD"))
    private void txmods$started(CallbackInfo info) {
        ClientEvents.started((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void txmods$startTick(CallbackInfo info) {
        ClientEvents.startTick((Minecraft) (Object) this);
    }

    @Inject(method = "tick", at = @At("RETURN"))
    private void txmods$endTick(CallbackInfo info) {
        ClientEvents.endTick((Minecraft) (Object) this);
    }
}
