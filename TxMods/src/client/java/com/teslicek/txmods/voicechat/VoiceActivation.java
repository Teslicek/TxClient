package com.teslicek.txmods.voicechat;

import java.util.Locale;
import net.minecraft.network.chat.Component;

public enum VoiceActivation {
    PUSH_TO_TALK,
    VOICE;

    public Component label() {
        return Component.translatable("txmods.voice.activation." + this.name().toLowerCase(Locale.ROOT));
    }
}
