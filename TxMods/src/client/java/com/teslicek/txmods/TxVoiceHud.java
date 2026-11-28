package com.teslicek.txmods;

import com.teslicek.txmods.voicechat.VoiceChat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class TxVoiceHud {

    private static final int SIZE   = 16;
    private static final int MARGIN = 16;

    private TxVoiceHud() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Identifier icon = VoiceChat.hudIcon();

        if (icon == null || !TxModsClient.isHudVisible(Minecraft.getInstance()))
            return;

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, icon, MARGIN, graphics.guiHeight() - MARGIN - SIZE, SIZE, SIZE);
    }
}
