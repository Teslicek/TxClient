package com.teslicek.txmods.ui;

import java.lang.reflect.Method;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ModMenuBridge {

    private static final String MODMENU_API = "com.terraformersmc.modmenu.api.ModMenuApi";

    private static final int HALF_BUTTON_WIDTH = 98;

    private static final int FULL_BUTTON_WIDTH = 204;

    private ModMenuBridge() {
    }

    public static boolean isAvailable() {
        return FabricLoader.getInstance().isModLoaded("modmenu");
    }

    public static boolean addModsButton(PauseScreen screen, GridLayout.RowHelper rows) {
        return addModsButton(screen, rows, HALF_BUTTON_WIDTH);
    }

    public static boolean addFullWidthModsButton(PauseScreen screen, GridLayout.RowHelper rows) {
        return addModsButton(screen, rows, FULL_BUTTON_WIDTH);
    }

    private static boolean addModsButton(PauseScreen screen, GridLayout.RowHelper rows, int width) {
        if (!isAvailable())
            return false;

        try {
            Class<?> api = Class.forName(MODMENU_API);
            Method createText = api.getMethod("createModsButtonText");
            Method createScreen = api.getMethod("createModsScreen", Screen.class);
            Component text = (Component) createText.invoke(null);
            Button button = Button.builder(text, b -> openModsScreen(createScreen, screen)).width(width).build();

            if (width >= FULL_BUTTON_WIDTH)
                rows.addChild(button, 2);
            else
                rows.addChild(button);

            return true;
        }
        catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Mod Menu is loaded but its pause menu API is unavailable", error);
        }
    }

    private static void openModsScreen(Method createScreen, PauseScreen screen) {
        try {
            Screen modsScreen = (Screen) createScreen.invoke(null, screen);
            Minecraft.getInstance().gui.setScreen(modsScreen);
        }
        catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Mod Menu is loaded but its pause menu API is unavailable", error);
        }
    }
}
