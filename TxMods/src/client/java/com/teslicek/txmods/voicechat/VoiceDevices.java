package com.teslicek.txmods.voicechat;

import java.util.List;
import net.minecraft.network.chat.Component;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;

public final class VoiceDevices {

    private static final String OPENAL_PREFIX = "OpenAL Soft on ";

    private VoiceDevices() {
    }

    public static List<String> microphones() {
        return list(ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
    }

    public static List<String> speakers() {
        return list(ALC11.ALC_ALL_DEVICES_SPECIFIER);
    }

    public static Component label(String device) {
        if (device.isEmpty())
            return Component.translatable("txmods.voice.device.default");

        return Component.literal(device.startsWith(OPENAL_PREFIX) ? device.substring(OPENAL_PREFIX.length()) : device);
    }

    private static List<String> list(int specifier) {
        List<String> devices = ALUtil.getStringList(0L, specifier);

        if (devices == null)
            return List.of();

        return devices;
    }
}
