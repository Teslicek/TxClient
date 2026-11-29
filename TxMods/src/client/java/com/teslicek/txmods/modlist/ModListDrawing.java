package com.teslicek.txmods.modlist;

import java.text.NumberFormat;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

final class ModListDrawing {

    static final int JAVA_BACKGROUND = -2271658;
    static final int BADGE_TEXT      = -3487030;

    private ModListDrawing() {
    }

    static FormattedText trimmed(Font font, Component text, int maxWidth) {
        if (font.width(text) <= maxWidth)
            return text;

        FormattedText ellipsis = FormattedText.of("...");

        return FormattedText.composite(font.substrByWidth(text, maxWidth - font.width(ellipsis)), ellipsis);
    }

    static void wrappedString(GuiGraphicsExtractor graphics, String text, int x, int y, int wrapWidth, int lines, int color) {
        Font   font    = Minecraft.getInstance().font;
        String trimmed = text;

        while (trimmed.endsWith("\n"))
            trimmed = trimmed.substring(0, trimmed.length() - 1);

        List<FormattedText> split = font.getSplitter().splitLines(Component.literal(trimmed), wrapWidth, Style.EMPTY);

        for (int index = 0; index < split.size() && index < lines; index ++) {
            FormattedText renderable = split.get(index);

            if (index == lines - 1 && split.size() > lines)
                renderable = FormattedText.composite(split.get(index), FormattedText.of("..."));

            FormattedCharSequence line = Language.getInstance().getVisualOrder(renderable);
            int                   lineX = font.isBidirectional() ? x + wrapWidth - font.width(line) : x;

            graphics.text(font, line, lineX, y + index * 9, color);
        }
    }

    static void badges(GuiGraphicsExtractor graphics, ModInfo mod, int startX, int y, int maxX) {
        Font font = Minecraft.getInstance().font;
        int  x    = startX;

        for (ModBadge badge : mod.badges()) {
            FormattedCharSequence text  = badge.text().getVisualOrderText();
            int                   width = font.width(text) + 6;

            if (x + width >= maxX)
                continue;

            badge(graphics, font, x, y, width, text, badge.outlineColor(), badge.fillColor());
            x += width + 3;
        }
    }

    static Component numeric(String key, int[]... args) {
        NumberFormat format   = NumberFormat.getInstance();
        Object[]     realArgs = new Object[args.length];
        int[]        override = new int[args.length];

        for (int index = 0; index < args.length; index ++) {
            int[] arg = args[index];

            realArgs[index] = arg.length == 1 ? format.format(arg[0]) : format.format(arg[0]) + "/" + format.format(arg[1]);
            override[index] = arg.length == 1 ? arg[0] : -1;
        }

        String lastKey = key;

        for (int flags = (1 << args.length) - 1; flags >= 0; flags --) {
            StringBuilder fullKey = new StringBuilder(key);

            for (int index = 0; index < args.length; index ++) {
                fullKey.append('.');

                if ((flags & 1 << index) != 0 && override[index] != -1)
                    fullKey.append(override[index]);
                else
                    fullKey.append('n');
            }

            lastKey = fullKey.toString();

            if (Language.getInstance().has(lastKey))
                return Component.translatable(lastKey, realArgs);
        }

        return Component.translatable(lastKey, realArgs);
    }

    private static void badge(GuiGraphicsExtractor graphics, Font font, int x, int y, int tagWidth, FormattedCharSequence text, int outlineColor, int fillColor) {
        graphics.fill(x + 1, y - 1, x + tagWidth, y, outlineColor);
        graphics.fill(x, y, x + 1, y + 9, outlineColor);
        graphics.fill(x + 1, y + 9, x + tagWidth, y + 10, outlineColor);
        graphics.fill(x + tagWidth, y, x + tagWidth + 1, y + 9, outlineColor);
        graphics.fill(x + 1, y, x + tagWidth, y + 9, fillColor);
        graphics.text(font, text, (int) (x + 1 + (tagWidth - font.width(text)) / 2.0F), y + 1, BADGE_TEXT, false);
    }
}
