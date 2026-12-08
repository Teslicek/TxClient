package com.teslicek.txoptimizations;

import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import net.minecraft.util.FormattedCharSequence;

public final class TextContentCache {

    private static final int                                SLOTS       = 4096;
    private static final TextFeatureRenderer.Content.Text[] TEXTS       = new TextFeatureRenderer.Content.Text[SLOTS];
    private static final Background[]                       BACKGROUNDS = new Background[SLOTS];

    private TextContentCache() {
    }

    public static TextFeatureRenderer.Content.Text text(float x, float y, FormattedCharSequence string, boolean dropShadow, int color, int backgroundColor, int outlineColor) {
        int                              slot = HashCommon.mix(System.identityHashCode(string) + 31 * (color + 31 * (backgroundColor + 31 * outlineColor))) & SLOTS - 1;
        TextFeatureRenderer.Content.Text last = TEXTS[slot];

        if (last != null && last.string() == string && Float.floatToRawIntBits(last.x()) == Float.floatToRawIntBits(x) && Float.floatToRawIntBits(last.y()) == Float.floatToRawIntBits(y) && last.dropShadow() == dropShadow && last.color() == color && last.backgroundColor() == backgroundColor && last.outlineColor() == outlineColor)
            return last;

        TextFeatureRenderer.Content.Text text = new TextFeatureRenderer.Content.Text(x, y, string, dropShadow, color, backgroundColor, outlineColor);

        TEXTS[slot] = text;

        return text;
    }

    public static TextRenderable background(Font font, float x0, float y0, float x1, float y1, int color) {
        int        generation = TextLayoutCache.generation();
        int        x0Bits     = Float.floatToRawIntBits(x0);
        int        y0Bits     = Float.floatToRawIntBits(y0);
        int        x1Bits     = Float.floatToRawIntBits(x1);
        int        y1Bits     = Float.floatToRawIntBits(y1);
        int        slot       = HashCommon.mix((((x0Bits * 31 + y0Bits) * 31 + x1Bits) * 31 + y1Bits) * 31 + color) & SLOTS - 1;
        Background last       = BACKGROUNDS[slot];

        if (last != null && last.font() == font && last.generation() == generation && last.x0Bits() == x0Bits && last.y0Bits() == y0Bits && last.x1Bits() == x1Bits && last.y1Bits() == y1Bits && last.color() == color)
            return last.quad();

        TextRenderable quad = font.prepareBackground(x0, y0, x1, y1, color);

        BACKGROUNDS[slot] = new Background(font, generation, x0Bits, y0Bits, x1Bits, y1Bits, color, quad);

        return quad;
    }

    private record Background(Font font, int generation, int x0Bits, int y0Bits, int x1Bits, int y1Bits, int color, TextRenderable quad) {
    }
}
