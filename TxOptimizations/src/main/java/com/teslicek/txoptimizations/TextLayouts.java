package com.teslicek.txoptimizations;

import net.minecraft.client.gui.Font;
import org.jspecify.annotations.Nullable;

public interface TextLayouts {

    Font.@Nullable PreparedText txoptimizations$layout(Font font, int generation, boolean outline);

    void txoptimizations$setLayout(Font font, int generation, boolean outline, Font.PreparedText layout);

    Font.@Nullable PreparedText txoptimizations$frameLayout(Font font, int dispatch, boolean outline);

    void txoptimizations$setFrameLayout(Font font, int dispatch, boolean outline, Font.PreparedText layout);
}
