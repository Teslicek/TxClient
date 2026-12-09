package com.teslicek.txoptimizations;

import net.minecraft.client.gui.screens.Overlay;
import org.jspecify.annotations.Nullable;

public interface HiddenReload {

    boolean txoptimizations$passesInput();

    static @Nullable Overlay inputOverlay(@Nullable Overlay overlay) {
        return overlay instanceof HiddenReload hidden && hidden.txoptimizations$passesInput() ? null : overlay;
    }
}
