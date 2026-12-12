package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.authlib.GameProfile;
import com.teslicek.txoptimizations.ChatSessionCache;
import com.teslicek.txoptimizations.PickupParticleStates;
import com.teslicek.txoptimizations.ProfileCommands;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ItemPickupParticle;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.RemoteChatSession;
import net.minecraft.util.SignatureValidator;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class ClientPacketListenerMixin {

    @Inject(method = "sendCommand", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$runProfileCommand(String command, CallbackInfo ci) {
        if (ProfileCommands.execute((ClientPacketListener) (Object) this, command))
            ci.cancel();
    }

    @Inject(method = "sendUnattendedCommand", at = @At("HEAD"), cancellable = true)
    private void txoptimizations$runUnattendedProfileCommand(String command, Screen screenAfterCommand, CallbackInfo ci) {
        if (ProfileCommands.execute((ClientPacketListener) (Object) this, command))
            ci.cancel();
    }

    @WrapOperation(method = "initializeChatSession", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/chat/RemoteChatSession$Data;validate(Lcom/mojang/authlib/GameProfile;Lnet/minecraft/util/SignatureValidator;)Lnet/minecraft/network/chat/RemoteChatSession;"), require = 1)
    private RemoteChatSession txoptimizations$validateOnce(RemoteChatSession.Data data, GameProfile profile, SignatureValidator validator, Operation<RemoteChatSession> original) {
        ChatSessionCache.Key key    = ChatSessionCache.key(Minecraft.getInstance().services().servicesKeySet(), profile.id(), data);
        RemoteChatSession    cached = ChatSessionCache.find(key);

        if (cached != null)
            return cached;

        RemoteChatSession session = original.call(data, profile, validator);

        ChatSessionCache.store(key, session);

        return session;
    }

    @WrapOperation(method = "handleTakeItemEntity", at = @At(value = "NEW", target = "net/minecraft/client/particle/ItemPickupParticle"), require = 1)
    private ItemPickupParticle txoptimizations$extractSecondPickupState(ClientLevel level, EntityRenderState itemState, Entity target, Vec3 movement, Operation<ItemPickupParticle> original, @Local(ordinal = 0) Entity from) {
        ItemPickupParticle particle = original.call(level, itemState, target, movement);
        EntityRenderState  other    = Minecraft.getInstance().getEntityRenderDispatcher().extractEntity(from, 1.0F);

        other.outlineColor = 0;
        ((PickupParticleStates) particle).txoptimizations$setOtherState(other);

        return particle;
    }
}
