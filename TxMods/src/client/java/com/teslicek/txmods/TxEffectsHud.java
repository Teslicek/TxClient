package com.teslicek.txmods;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public final class TxEffectsHud {

    private static final Identifier EFFECT_BG              = Identifier.withDefaultNamespace("container/inventory/effect_background");
    private static final Identifier EFFECT_BG_AMBIENT      = Identifier.withDefaultNamespace("container/inventory/effect_background_ambient");
    private static final int        ROW_HEIGHT             = 32;
    private static final int        ROW_VERTICAL_STEP      = ROW_HEIGHT + 3;
    private static final int        TEXT_X                 = 28;
    private static final int        TEXT_Y_NAME            = 6;
    private static final int        TEXT_GAP               = 2;
    private static final int        TEXT_RIGHT_PADDING     = 10;
    private static final int        MAX_NUMBERED_AMPLIFIER = 9;

    private TxEffectsHud() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.gui.hud.isHidden())
            return;

        if (mc.player == null)
            return;

        if (mc.gui.screen() != null && mc.level == null)
            return;

        if (mc.level == null)
            return;

        Font  font     = mc.font;
        int   sw       = mc.getWindow().getGuiScaledWidth();
        int   margin   = 6;
        int   textRoom = sw - margin * 2 - TEXT_X - TEXT_RIGHT_PADDING;
        float tickRate = mc.level.tickRateManager().tickrate();

        List<MobEffectInstance> list = new ArrayList<>(mc.player.getActiveEffects());

        if (list.isEmpty())
            return;

        list.sort(Comparator.comparing(TxEffectsHud::effectSortKey));

        int y = margin + TxMinimapHud.effectsColumnStartY(mc);

        for (MobEffectInstance inst : list) {
            FormattedCharSequence name     = fit(font, nameLine(inst), textRoom);
            FormattedCharSequence duration = fit(font, MobEffectUtil.formatDuration(inst, 1.0F, tickRate), textRoom);
            int                   textW    = Math.max(font.width(name), font.width(duration));
            int                   rowW     = TEXT_X + textW + TEXT_RIGHT_PADDING;
            int                   x0       = TxMinimapHud.effectsRowLeft(sw, rowW, mc);
            Identifier            bg       = inst.isAmbient() ? EFFECT_BG_AMBIENT : EFFECT_BG;

            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, bg, x0, y, rowW, ROW_HEIGHT);
            graphics.text(font, name, x0 + TEXT_X, y + TEXT_Y_NAME, 0xFFFFFFFF, true);
            graphics.text(font, duration, x0 + TEXT_X, y + TEXT_Y_NAME + font.lineHeight + TEXT_GAP, 0xFFC6C6C6, true);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(inst.getEffect()), x0 + 7, y + 7, 18, 18);

            y += ROW_VERTICAL_STEP;
        }
    }

    private static String effectSortKey(MobEffectInstance inst) {
        return inst.getEffect().getRegisteredName();
    }

    private static Component nameLine(MobEffectInstance inst) {
        MutableComponent name = inst.getEffect().value().getDisplayName().copy();
        int              amp  = inst.getAmplifier();

        if (amp >= 1 && amp <= MAX_NUMBERED_AMPLIFIER)
            name.append(CommonComponents.SPACE).append(Component.translatable("enchantment.level." + (amp + 1)));

        return name;
    }

    private static FormattedCharSequence fit(Font font, Component text, int width) {
        return Language.getInstance().getVisualOrder(font.substrByWidth(text, width));
    }
}
