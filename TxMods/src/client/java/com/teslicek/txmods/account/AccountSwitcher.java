package com.teslicek.txmods.account;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.services.FriendsService;
import com.mojang.authlib.services.MinecraftServicesDiscoveryService;
import com.mojang.authlib.services.ProfileResult;
import com.mojang.authlib.services.signaling.MinecraftServicesSignalingService;
import com.teslicek.txmods.mixin.MinecraftAccountAccessor;
import java.util.concurrent.CompletableFuture;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.gui.screens.social.RemoteFriendListUpdateHandler;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;

public final class AccountSwitcher {

    private AccountSwitcher() {
    }

    public static void apply(Minecraft client, LauncherAccount account) {
        if (client.level != null)
            throw new IllegalStateException("Cannot switch account while a world is loaded");

        User                              user      = account.toUser();
        MinecraftServicesDiscoveryService discovery = MinecraftServicesDiscoveryService.create(client.getProxy(), !account.offline(), SharedConstants.getCurrentVersion().id());

        UserApiService apiService = account.offline()
            ? UserApiService.OFFLINE
            : discovery.createUserApiService(user.getAccessToken());

        ProfileKeyPairManager keyPairManager = account.offline()
            ? ProfileKeyPairManager.EMPTY_KEY_MANAGER
            : ProfileKeyPairManager.create(apiService, user, client.gameDirectory.toPath());

        MinecraftAccountAccessor accessor = (MinecraftAccountAccessor) client;

        stopSocial(client, accessor);
        accessor.txmods$setUser(user);
        accessor.txmods$setProfileFuture(CompletableFuture.completedFuture(
            new ProfileResult(new GameProfile(user.getProfileId(), user.getName()))));
        accessor.txmods$setUserApiService(apiService);
        accessor.txmods$setProfileKeyPairManager(keyPairManager);
        startSocial(client, accessor, discovery, apiService, user, account.offline());
    }

    private static void stopSocial(Minecraft client, MinecraftAccountAccessor accessor) {
        client.getPlayerSocialManager().getPresenceHandler().sendOfflinePresence();

        MinecraftServicesSignalingService signaling = accessor.txmods$signalingClient();

        if (signaling != null)
            signaling.close();

        accessor.txmods$remoteFriendListUpdateHandler().close();
    }

    private static void startSocial(Minecraft client, MinecraftAccountAccessor accessor, MinecraftServicesDiscoveryService discovery, UserApiService apiService, User user, boolean offline) {
        FriendsService                friends = discovery.createFriendsService(user.getAccessToken());
        RemoteFriendListUpdateHandler updates = new RemoteFriendListUpdateHandler(friends, client);
        PlayerSocialManager           social  = new PlayerSocialManager(client, apiService, friends, updates);

        accessor.txmods$setRemoteFriendListUpdateHandler(updates);
        accessor.txmods$setPlayerSocialManager(social);

        if (social.isFriendListEnabled())
            updates.start();

        if (offline) {
            accessor.txmods$setSignalingClient(null);
            return;
        }

        MinecraftServicesSignalingService signaling = discovery.createSignalingService(user.getAccessToken());

        signaling.addPresenceListener(social.getPresenceHandler()::updatePresenceWith);
        signaling.addFriendsListener(update -> updates.applyFriendUpdate(update.updateType(), update.friendDto()));
        accessor.txmods$setSignalingClient(signaling);
        signaling.start();
    }
}
