package com.teslicek.txmods.account;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.User;

public record LauncherAccount(
    String name,
    UUID profileId,
    String type,
    String accessToken,
    Optional<String> xuid,
    Optional<String> clientId,
    Optional<Instant> expiresAt
) {

    public static final String OFFLINE_TYPE = "Offline";

    public boolean offline() {
        return OFFLINE_TYPE.equals(type);
    }

    public boolean expired(Instant now) {
        return expiresAt.isPresent() && !expiresAt.get().isAfter(now);
    }

    public boolean isCurrent(User user) {
        return profileId.equals(user.getProfileId());
    }

    public User toUser() {
        return new User(name, profileId, accessToken, xuid, clientId);
    }
}
