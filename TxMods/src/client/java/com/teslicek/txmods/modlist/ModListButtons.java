package com.teslicek.txmods.modlist;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.mixin.ScreenAddWidgetInvoker;
import com.teslicek.txmods.ui.ClassicPauseMenu;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.contents.TranslatableContents;

public final class ModListButtons {

    public static final int HIDDEN_REALMS_NOTIFICATIONS = -99999;

    private ModListButtons() {
    }

    public static void addTitleButton(TitleScreen screen, int realmsY) {
        Button realms = realmsButton(screen, realmsY);

        realms.setWidth(ClassicPauseMenu.HALF_BUTTON_WIDTH);
        ((ScreenAddWidgetInvoker) screen).txmods$addRenderableWidget(modsButton(screen).bounds(screen.width / 2 + 2, realmsY, ClassicPauseMenu.HALF_BUTTON_WIDTH, 20).build());
    }

    public static boolean addPauseButton(Screen screen, GridLayout.RowHelper rows, boolean fullWidth) {
        if (!TxModsConfig.enabled(Tweak.MOD_LIST))
            return false;

        if (fullWidth)
            rows.addChild(modsButton(screen).width(ClassicPauseMenu.FULL_BUTTON_WIDTH).build(), 2);
        else
            rows.addChild(modsButton(screen).width(ClassicPauseMenu.HALF_BUTTON_WIDTH).build());

        return true;
    }

    public static String titleModCount() {
        String count       = ModCatalog.get().displayedCount();
        String specificKey = "modmenu.mods." + count;

        return I18n.get(Language.getInstance().has(specificKey) ? specificKey : "modmenu.mods.n", count);
    }

    private static Button.Builder modsButton(Screen screen) {
        return Button.builder(ModsScreen.TITLE, button -> Minecraft.getInstance().gui.setScreen(new ModsScreen(screen)));
    }

    private static Button realmsButton(TitleScreen screen, int realmsY) {
        for (GuiEventListener child : screen.children()) {
            if (child instanceof Button button && button.getY() == realmsY && button.getMessage().getContents() instanceof TranslatableContents translatable && translatable.getKey().equals("menu.online"))
                return button;
        }

        throw new IllegalStateException("TxMods mod list: the title screen has no Realms button at y " + realmsY);
    }
}
