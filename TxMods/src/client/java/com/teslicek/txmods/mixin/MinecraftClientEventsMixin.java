package com.teslicek.txmods.mixin;

import com.teslicek.txmods.ClientEvents;
import com.teslicek.txmods.ModResourcePack;
import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.RepositorySource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class MinecraftClientEventsMixin {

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
