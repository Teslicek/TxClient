package com.teslicek.txmods;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum Tweak {
    ZOOM,
    FULLBRIGHT,
    ORE_ESP,
    CONTAINER_PREVIEW,
    ALWAYS_SPRINT,
    ANTI_DARKNESS,
    NO_FOG,
    ARMOR_HUD,
    EFFECTS_HUD,
    MELEE_TOOLTIP,
    SPECTATOR_OUTLINES,
    INVISIBLE_PLAYERS,
    CROSSHAIR_TARGET_OUTLINE,
    PEARL_PREVIEW,
    TNT_HOLOGRAM,
    MINIMAP,
    BLOCK_OUTLINES,
    FREECAM,
    OFFHAND_PLACE_CLICKER,
    CLEAN_SCREENS,
    CLASSIC_PAUSE_MENU,
    CLASSIC_MENUS,
    MOD_LIST,
    PUBLIC_SERVER_LIST,
    ACCOUNT_SWITCHER,
    FREE_CURSOR,
    AUTO_GG,
    ANTI_AFK,
    DOUBLE_TAP_DROP,
    BLOCK_SERVER_FONTS,
    NO_JUMP_DELAY,
    VOICE_CHAT,
    SCREENSHOT_FOLDER,
    SERVER_PACK_CONTROL;

    public String id() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    public Component label() {
        return Component.translatable("txmods.tweak." + this.id());
    }
}
