package com.teslicek.txmods;

import net.minecraft.util.Util;

public final class DoubleTapDrop {

    private static final long WINDOW_MILLIS = 350;

    private static long armedAt   = Long.MIN_VALUE;
    private static int  armedSlot = -1;

    private DoubleTapDrop() {
    }

    public static boolean confirm(int slot) {
        long now = Util.getMillis();

        if (slot == armedSlot && now - armedAt <= WINDOW_MILLIS) {
            armedSlot = -1;
            return true;
        }

        armedAt   = now;
        armedSlot = slot;

        return false;
    }
}
