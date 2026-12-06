package com.teslicek.txoptimizations;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.debug.DebugEntrySystemSpecs;

public final class ClassPreload {

    private static final String LIST       = "txoptimizations.preload.txt";
    private static final String INITIALIZE = "net.minecraft.client.gui.screens.MenuScreens";

    private ClassPreload() {
    }

    public static void start() {
        Thread.ofPlatform().daemon().name("TxOptimizations Class Preload").start(ClassPreload::load);
    }

    private static void load() {
        ClassLoader loader = Minecraft.class.getClassLoader();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(loader.getResourceAsStream(LIST), StandardCharsets.UTF_8))) {
            for (String name : reader.readAllLines())
                Class.forName(name, false, loader).getDeclaredConstructors();

            Class.forName(INITIALIZE, true, loader);
            DebugEntrySystemSpecs.getCpuInfo();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        } catch (ClassNotFoundException exception) {
            throw new IllegalStateException("Class to preload is missing", exception);
        }
    }
}
