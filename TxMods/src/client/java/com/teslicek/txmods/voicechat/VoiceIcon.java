package com.teslicek.txmods.voicechat;

import java.util.Locale;
import net.minecraft.data.AtlasIds;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.objects.AtlasSprite;
import net.minecraft.resources.Identifier;

enum VoiceIcon {
    TALKING,
    IDLE,
    MUTED,
    DEAFENED,
    DISCONNECTED;

    private final Identifier sprite = Identifier.fromNamespaceAndPath("txmods", "voicechat/" + this.name().toLowerCase(Locale.ROOT));
    private final Component  suffix = Component.literal(" ").append(Component.object(new AtlasSprite(AtlasIds.GUI, this.sprite)));

    Identifier sprite() {
        return this.sprite;
    }

    Component suffix() {
        return this.suffix;
    }
}
