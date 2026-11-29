package com.teslicek.txmods.security;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

public final class FontGuard {

    private static final String SERVER_PACK_PREFIX = "server/";

    private FontGuard() {
    }

    public static boolean blocksServerFont(ResourceManager resourceManager, Identifier file) {
        if (!TxModsConfig.enabled(Tweak.BLOCK_SERVER_FONTS))
            return false;

        Optional<Resource> resource = resourceManager.getResource(file);

        return resource.isPresent() && resource.get().sourcePackId().startsWith(SERVER_PACK_PREFIX);
    }
}
