package com.teslicek.txmods;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.Holder;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public final class TxEffectsHud {

    static final int EFFECTS_MARGIN = 6;

    private static final Identifier                            EFFECT_BG              = Identifier.withDefaultNamespace("container/inventory/effect_background");
    private static final Identifier                            EFFECT_BG_AMBIENT      = Identifier.withDefaultNamespace("container/inventory/effect_background_ambient");
    private static final int                                   ROW_HEIGHT             = 32;
    private static final int                                   ROW_VERTICAL_STEP      = ROW_HEIGHT + 3;
    private static final int                                   TEXT_X                 = 28;
    private static final int                                   TEXT_Y_NAME            = 6;
    private static final int                                   TEXT_GAP               = 2;
    private static final int                                   TEXT_RIGHT_PADDING     = 10;
    private static final int                                   MAX_NUMBERED_AMPLIFIER = 9;
    private static final float                                 DURATION_SCALE         = 1.0F;
    private static final long                                  INFINITE_DURATION      = Long.MIN_VALUE;
    private static final Component[]                           LEVEL_LABELS           = levelLabels();
    private static final Map<Holder<MobEffect>, EffectVisuals> VISUALS                = new IdentityHashMap<>();
    private static final Comparator<MobEffectInstance>         BY_REGISTERED_NAME     = Comparator.comparing(inst -> visuals(inst.getEffect()).registeredName());

    private static int fontGeneration;

    private TxEffectsHud() {
    }

    public static void render(GuiGraphicsExtractor graphics) {
        Minecraft mc = Minecraft.getInstance();

        if (!TxModsClient.isHudVisible(mc))
            return;

        Collection<MobEffectInstance> active = mc.player.getActiveEffects();

        if (active.isEmpty())
            return;

        Font  font     = mc.font;
        int   sw       = mc.getWindow().getGuiScaledWidth();
        int   textRoom = sw - EFFECTS_MARGIN * 2 - TEXT_X - TEXT_RIGHT_PADDING;
        float tickRate = mc.level.tickRateManager().tickrate();

        List<MobEffectInstance> list = new ArrayList<>(active);

        list.sort(BY_REGISTERED_NAME);

        int y = EFFECTS_MARGIN + TxMinimapHud.effectsColumnStartY(mc);

        Language language = Language.getInstance();

        for (MobEffectInstance inst : list) {
            EffectVisuals visuals = visuals(inst.getEffect());
            EffectText    text    = visuals.text();

            text.prepare(font, language, textRoom, visuals.name(), inst, tickRate);

            int        textW = Math.max(text.nameWidth, text.durationWidth);
            int        rowW  = TEXT_X + textW + TEXT_RIGHT_PADDING;
            int        x0    = TxMinimapHud.effectsRowLeft(sw, rowW, mc);
            Identifier bg    = inst.isAmbient() ? EFFECT_BG_AMBIENT : EFFECT_BG;

            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, bg, x0, y, rowW, ROW_HEIGHT);
            graphics.text(font, text.name, x0 + TEXT_X, y + TEXT_Y_NAME, 0xFFFFFFFF, true);
            graphics.text(font, text.duration, x0 + TEXT_X, y + TEXT_Y_NAME + font.lineHeight + TEXT_GAP, 0xFFC6C6C6, true);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, visuals.sprite(), x0 + 7, y + 7, 18, 18);

            y += ROW_VERTICAL_STEP;
        }
    }

    private static EffectVisuals visuals(Holder<MobEffect> effect) {
        return VISUALS.computeIfAbsent(effect, TxEffectsHud::createVisuals);
    }

    public static void fontsChanged() {
        fontGeneration ++;
    }

    private static EffectVisuals createVisuals(Holder<MobEffect> effect) {
        return new EffectVisuals(effect.getRegisteredName(), effect.value().getDisplayName(), Hud.getMobEffectSprite(effect), new EffectText());
    }

    private static Component nameLine(Component displayName, int amp) {
        if (amp < 1 || amp > MAX_NUMBERED_AMPLIFIER)
            return displayName;

        return displayName.copy().append(CommonComponents.SPACE).append(LEVEL_LABELS[amp - 1]);
    }

    private static Component[] levelLabels() {
        Component[] labels = new Component[MAX_NUMBERED_AMPLIFIER];

        for (int amp = 1; amp <= MAX_NUMBERED_AMPLIFIER; amp++)
            labels[amp - 1] = Component.translatable("enchantment.level." + (amp + 1));

        return labels;
    }

    private static FormattedCharSequence fit(Font font, Language language, Component text, int width) {
        return language.getVisualOrder(font.substrByWidth(text, width));
    }

    private record EffectVisuals(String registeredName, Component name, Identifier sprite, EffectText text) {
    }

    private static final class EffectText {

        private Font                  font;
        private Language              language;
        private int                   room;
        private int                   generation;
        private int                   amplifier;
        private long                  durationKey;
        private FormattedCharSequence name;
        private int                   nameWidth;
        private FormattedCharSequence duration;
        private int                   durationWidth;

        private void prepare(Font font, Language language, int room, Component displayName, MobEffectInstance effect, float tickRate) {
            boolean layoutChanged = this.font != font || this.language != language || this.room != room || this.generation != fontGeneration;

            if (layoutChanged) {
                this.font       = font;
                this.language   = language;
                this.room       = room;
                this.generation = fontGeneration;
            }

            int  amplifier   = effect.getAmplifier();
            long durationKey = durationKey(effect, tickRate);

            if (layoutChanged || this.name == null || this.amplifier != amplifier) {
                this.name      = fit(font, language, nameLine(displayName, amplifier), room);
                this.nameWidth = font.width(this.name);
                this.amplifier = amplifier;
            }

            if (layoutChanged || this.duration == null || this.durationKey != durationKey) {
                this.duration      = fit(font, language, MobEffectUtil.formatDuration(effect, DURATION_SCALE, tickRate), room);
                this.durationWidth = font.width(this.duration);
                this.durationKey   = durationKey;
            }
        }

        private static long durationKey(MobEffectInstance effect, float tickRate) {
            if (effect.isInfiniteDuration())
                return INFINITE_DURATION;

            return Mth.floor(Mth.floor(effect.getDuration() * DURATION_SCALE) / tickRate);
        }
    }
}
