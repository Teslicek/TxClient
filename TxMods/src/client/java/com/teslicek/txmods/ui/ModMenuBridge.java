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

    private ModMenuBridge() {
    }

    public static boolean addModsButton(PauseScreen screen, GridLayout.RowHelper rows) {
        if (!FabricLoader.getInstance().isModLoaded("modmenu"))
            return false;

        try {
            Class<?> api = Class.forName(MODMENU_API);
            Method createText = api.getMethod("createModsButtonText");
            Method createScreen = api.getMethod("createModsScreen", Screen.class);
            Component text = (Component) createText.invoke(null);

            rows.addChild(
                Button.builder(text, button -> openModsScreen(createScreen, screen)).width(98).build()
            );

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
