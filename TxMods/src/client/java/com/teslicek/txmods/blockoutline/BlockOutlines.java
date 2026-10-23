package com.teslicek.txmods.blockoutline;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

public final class BlockOutlines {

    private static final float DARKEN = 0.8F;

    private static KeyMapping toggleKey;

    private BlockOutlines() {
    }

    public static void register() {
        toggleKey = TxModsClient.key("key.txmods.block_outlines", InputConstants.KEY_O);
        ClientTickEvents.END_CLIENT_TICK.register(BlockOutlines::onEndClientTick);
    }

    public static boolean shouldOutline(Identifier name) {
        return TxModsConfig.blockOutlines() && name.getPath().startsWith("block/");
    }

    public static void apply(NativeImage image, int frameWidth, int frameHeight) {
        if (image.format() != NativeImage.Format.RGBA)
            return;

        if (frameWidth < 1 || frameHeight < 1)
            return;

        int thickness   = Math.max(1, frameWidth / 16);
        int imageWidth  = image.getWidth();
        int imageHeight = image.getHeight();

        for (int originY = 0; originY + frameHeight <= imageHeight; originY += frameHeight) {
            for (int originX = 0; originX + frameWidth <= imageWidth; originX += frameWidth)
                darkenFrame(image, originX, originY, frameWidth, frameHeight, thickness);
        }
    }

    private static void darkenFrame(NativeImage image, int originX, int originY, int frameWidth, int frameHeight, int thickness) {
        int maxX = frameWidth - thickness;
        int maxY = frameHeight - thickness;

        for (int y = 0; y < frameHeight; y++) {
            for (int x = 0; x < frameWidth; x++) {
                if (x >= thickness && y >= thickness && x < maxX && y < maxY)
                    continue;

                int pixel = image.getPixel(originX + x, originY + y);

                if (ARGB.alpha(pixel) == 0)
                    continue;

                image.setPixel(originX + x, originY + y, ARGB.scaleRGB(pixel, DARKEN));
            }
        }
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (!TxModsConfig.enabled(Tweak.BLOCK_OUTLINES))
                continue;

            boolean enabled = !TxModsConfig.blockOutlines();
            TxModsConfig.setBlockOutlines(enabled);
            TxModsClient.overlayToggle(client, "Block outlines", enabled);
            client.reloadResourcePacks();
        }
    }
}
