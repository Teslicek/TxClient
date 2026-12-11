package com.teslicek.txmods.account;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.authlib.services.ProfileResult;
import com.teslicek.txmods.mixin.MinecraftAccountAccessor;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;

public final class AccountSwitcher {

    private AccountSwitcher() {
    }

    public static void apply(Minecraft client, LauncherAccount account) {
        if (client.level != null)
            throw new IllegalStateException("Cannot switch account while a world is loaded");

        User user = account.toUser();

        UserApiService apiService = account.offline()
            ? UserApiService.OFFLINE
            : MinecraftServicesDiscoveryService.create(client.getProxy(), true, SharedConstants.getCurrentVersion().id()).createUserApiService(user.getAccessToken());

        ProfileKeyPairManager keyPairManager = account.offline()
            ? ProfileKeyPairManager.EMPTY_KEY_MANAGER
            : ProfileKeyPairManager.create(apiService, user, client.gameDirectory.toPath());

        MinecraftAccountAccessor accessor = (MinecraftAccountAccessor) client;

        accessor.txmods$setUser(user);
        accessor.txmods$setProfileFuture(CompletableFuture.completedFuture(
            new ProfileResult(new GameProfile(user.getProfileId(), user.getName()))));
        accessor.txmods$setUserApiService(apiService);
        accessor.txmods$setProfileKeyPairManager(keyPairManager);
    }
}
