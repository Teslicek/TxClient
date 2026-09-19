package com.teslicek.txmods.mixin;

import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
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
}
