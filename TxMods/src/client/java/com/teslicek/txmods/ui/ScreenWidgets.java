package com.teslicek.txmods.ui;

import com.teslicek.txmods.mixin.ScreenRemoveInvoker;
import java.util.function.Predicate;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenWidgets {

    private ScreenWidgets() {
    }

    public static void removeIf(Screen screen, Predicate<GuiEventListener> filter) {
        ScreenRemoveInvoker remove = (ScreenRemoveInvoker) screen;

        for (GuiEventListener child : screen.children().stream().filter(filter).toList())
            remove.txmods$invokeRemove(child);
    }
}
