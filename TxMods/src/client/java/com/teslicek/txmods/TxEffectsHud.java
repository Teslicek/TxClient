package com.teslicek.txmods;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Hud;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;

public final class TxEffectsHud {

    private static final Identifier EFFECT_BG        = Identifier.withDefaultNamespace("container/inventory/effect_background");
    private static final Identifier EFFECT_BG_AMBIENT = Identifier.withDefaultNamespace("container/inventory/effect_background_ambient");
    private static final int        ROW_HEIGHT          = 32;
    private static final int        ROW_VERTICAL_STEP   = ROW_HEIGHT + 3;
    private static final int        TEXT_X              = 28;
    private static final int        TEXT_Y_NAME         = 6;
    private static final int        TEXT_GAP            = 2;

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

        Font    font   = mc.font;
        int     sw     = mc.getWindow().getGuiScaledWidth();
        int     margin = 6;
        boolean wide   = sw >= 120;
        int     maxRow = wide ? Math.min(120, sw - margin - 24) : 48;
        float   tickRate = mc.level.tickRateManager().tickrate();

        List<MobEffectInstance> list = new ArrayList<>(mc.player.getActiveEffects());

        if (list.isEmpty())
            return;

        list.sort(Comparator.comparing(TxEffectsHud::effectSortKey));

        int y = margin + minimapColumnOffset(mc);

        for (MobEffectInstance inst : list) {
            Component name     = nameLine(inst);
            Component duration = MobEffectUtil.formatDuration(inst, 1.0F, tickRate);
            int       textW    = Math.max(font.width(name), font.width(duration));
            int       rowW     = Math.min(maxRow, TEXT_X + textW + 10);
            int       x0       = minimapRowLeft(mc, sw, rowW, margin);
            Identifier bg     = inst.isAmbient() ? EFFECT_BG_AMBIENT : EFFECT_BG;

            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, bg, x0, y, rowW, ROW_HEIGHT);
            graphics.text(font, name, x0 + TEXT_X, y + TEXT_Y_NAME, 0xFFFFFFFF, true);
            graphics.text(font, duration, x0 + TEXT_X, y + TEXT_Y_NAME + font.lineHeight + TEXT_GAP, 0xFFC6C6C6, true);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, Hud.getMobEffectSprite(inst.getEffect()), x0 + 7, y + 7, 18, 18);

            y += ROW_VERTICAL_STEP;
        }
    }

    private static int minimapColumnOffset(Minecraft mc) {
        try {
            Class<?> minimapHud = Class.forName("com.teslicek.txmods.TxMinimapHud");
            Object offset = minimapHud.getMethod("effectsColumnStartY", Minecraft.class).invoke(null, mc);

            return (Integer) offset;
        }
        catch (ReflectiveOperationException ignored) {
            return 0;
        }
    }

    private static int minimapRowLeft(Minecraft mc, int screenWidth, int rowWidth, int margin) {
        try {
            Class<?> minimapHud = Class.forName("com.teslicek.txmods.TxMinimapHud");
            Object left = minimapHud.getMethod("effectsRowLeft", int.class, int.class, Minecraft.class)
                .invoke(null, screenWidth, rowWidth, mc);

            return (Integer) left;
        }
        catch (ReflectiveOperationException ignored) {
            return screenWidth - margin - rowWidth;
        }
    }

    private static String effectSortKey(MobEffectInstance inst) {
        return inst.getEffect().getRegisteredName();
    }

    private static Component nameLine(MobEffectInstance inst) {
        Component name = inst.getEffect().value().getDisplayName();
        int       amp  = inst.getAmplifier();

        if (amp > 0)
            name = name.copy().append(" ").append(Component.translatable("potion.potency." + amp));

        return name;
    }
}
