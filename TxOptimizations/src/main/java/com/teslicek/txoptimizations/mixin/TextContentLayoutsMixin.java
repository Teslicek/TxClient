package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.TextLayouts;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.feature.TextFeatureRenderer;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(TextFeatureRenderer.Content.Text.class)
public abstract class TextContentLayoutsMixin implements TextLayouts {

    @Unique
    private @Nullable Font txoptimizations$font;

    @Unique
    private int txoptimizations$generation;

    @Unique
    private Font.@Nullable PreparedText txoptimizations$text;

    @Unique
    private Font.@Nullable PreparedText txoptimizations$outline;

    @Unique
    private @Nullable Font txoptimizations$frameFont;

    @Unique
    private int txoptimizations$frameDispatch;

    @Unique
    private Font.@Nullable PreparedText txoptimizations$frameText;

    @Unique
    private Font.@Nullable PreparedText txoptimizations$frameOutline;

    @Override
    public Font.@Nullable PreparedText txoptimizations$layout(Font font, int generation, boolean outline) {
        if (this.txoptimizations$font != font || this.txoptimizations$generation != generation)
            return null;

        return outline ? this.txoptimizations$outline : this.txoptimizations$text;
    }

    @Override
    public void txoptimizations$setLayout(Font font, int generation, boolean outline, Font.PreparedText layout) {
        if (this.txoptimizations$font != font || this.txoptimizations$generation != generation) {
            this.txoptimizations$font       = font;
            this.txoptimizations$generation = generation;
            this.txoptimizations$text       = null;
            this.txoptimizations$outline    = null;
        }

        if (outline)
            this.txoptimizations$outline = layout;
        else
            this.txoptimizations$text = layout;
    }

    @Override
    public Font.@Nullable PreparedText txoptimizations$frameLayout(Font font, int dispatch, boolean outline) {
        if (this.txoptimizations$frameFont != font || this.txoptimizations$frameDispatch != dispatch)
            return null;

        return outline ? this.txoptimizations$frameOutline : this.txoptimizations$frameText;
    }

    @Override
    public void txoptimizations$setFrameLayout(Font font, int dispatch, boolean outline, Font.PreparedText layout) {
        if (this.txoptimizations$frameFont != font || this.txoptimizations$frameDispatch != dispatch) {
            this.txoptimizations$frameFont     = font;
            this.txoptimizations$frameDispatch = dispatch;
            this.txoptimizations$frameText     = null;
            this.txoptimizations$frameOutline  = null;
        }

        if (outline)
            this.txoptimizations$frameOutline = layout;
        else
            this.txoptimizations$frameText = layout;
    }
}
