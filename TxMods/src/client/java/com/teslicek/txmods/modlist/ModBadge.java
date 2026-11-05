package com.teslicek.txmods.modlist;

import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public enum ModBadge {
    LIBRARY("modmenu.badge.library", -15698860, -16172759),
    CLIENT("modmenu.badge.clientsideOnly", -13939844, -15848875),
    DEPRECATED("modmenu.badge.deprecated", -8121306, -11334633),
    PATCHWORK_FORGE("modmenu.badge.forge", -14734014, -15722719),
    MINECRAFT("modmenu.badge.minecraft", -9474966, -13553617);

    private final Component text;
    private final int       outlineColor;
    private final int       fillColor;

    ModBadge(String translationKey, int outlineColor, int fillColor) {
        this.text         = Component.translatable(translationKey);
        this.outlineColor = outlineColor;
        this.fillColor    = fillColor;
    }

    public Component text() {
        return this.text;
    }

    public int outlineColor() {
        return this.outlineColor;
    }

    public int fillColor() {
        return this.fillColor;
    }

    public static @Nullable ModBadge fromKey(String key) {
        return switch (key) {
            case "library" -> LIBRARY;
            case "deprecated" -> DEPRECATED;
            default -> null;
        };
    }
}
