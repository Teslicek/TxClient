package com.teslicek.txmods.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.ProfileResult;
import com.mojang.authlib.services.signaling.MinecraftServicesSignalingService;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface MinecraftAccountAccessor {

    @Mutable
    @Accessor("user")
    void txmods$setUser(User user);

    @Mutable
    @Accessor("profileFuture")
    void txmods$setProfileFuture(CompletableFuture<ProfileResult> profileFuture);

    @Mutable
    @Accessor("userApiService")
    void txmods$setUserApiService(UserApiService userApiService);

    @Mutable
    @Accessor("profileKeyPairManager")
    void txmods$setProfileKeyPairManager(ProfileKeyPairManager profileKeyPairManager);

    @Accessor("signalingClient")
    @Nullable MinecraftServicesSignalingService txmods$signalingClient();

    @Mutable
    @Accessor("signalingClient")
    void txmods$setSignalingClient(@Nullable MinecraftServicesSignalingService signalingClient);

    @Accessor("remoteFriendListUpdateHandler")
    RemoteFriendListUpdateHandler txmods$remoteFriendListUpdateHandler();

    @Mutable
    @Accessor("remoteFriendListUpdateHandler")
    void txmods$setRemoteFriendListUpdateHandler(RemoteFriendListUpdateHandler remoteFriendListUpdateHandler);

    @Mutable
    @Accessor("playerSocialManager")
    void txmods$setPlayerSocialManager(PlayerSocialManager playerSocialManager);
}
