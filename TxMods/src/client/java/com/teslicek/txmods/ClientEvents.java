package com.teslicek.txmods;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import org.jspecify.annotations.Nullable;

public final class ClientEvents {

    private static final List<Consumer<Minecraft>>                                          START_TICK = new ArrayList<>();
    private static final List<Consumer<Minecraft>>                                          END_TICK   = new ArrayList<>();
    private static final List<Consumer<Minecraft>>                                          STARTED    = new ArrayList<>();
    private static final List<Consumer<Minecraft>>                                          DISCONNECT = new ArrayList<>();
    private static final List<GameMessageListener>                                          GAME       = new ArrayList<>();
    private static final List<Function<TooltipComponent, @Nullable ClientTooltipComponent>> TOOLTIPS   = new ArrayList<>();
    private static final List<KeyMapping>                                                   KEYS       = new ArrayList<>();

    private static boolean keysAdded;

    private ClientEvents() {
    }

    public static void onStartTick(Consumer<Minecraft> listener) {
        START_TICK.add(listener);
    }

    public static void onEndTick(Consumer<Minecraft> listener) {
        END_TICK.add(listener);
    }

    public static void onStarted(Consumer<Minecraft> listener) {
        STARTED.add(listener);
    }

    public static void onDisconnect(Consumer<Minecraft> listener) {
        DISCONNECT.add(listener);
    }

    public static void onGameMessage(GameMessageListener listener) {
        GAME.add(listener);
    }

    public static void onTooltip(Function<TooltipComponent, @Nullable ClientTooltipComponent> factory) {
        TOOLTIPS.add(factory);
    }

    public static void registerKey(KeyMapping mapping) {
        if (keysAdded)
            throw new IllegalStateException("Key mapping " + mapping.getName() + " was registered after the options were created");

        KEYS.add(mapping);
    }

    public static void startTick(Minecraft client) {
        for (Consumer<Minecraft> listener : START_TICK)
            listener.accept(client);
    }

    public static void endTick(Minecraft client) {
        for (Consumer<Minecraft> listener : END_TICK)
            listener.accept(client);
    }

    public static void started(Minecraft client) {
        for (Consumer<Minecraft> listener : STARTED)
            listener.accept(client);
    }

    public static void disconnected(Minecraft client) {
        for (Consumer<Minecraft> listener : DISCONNECT)
            listener.accept(client);
    }

    public static void gameMessage(Component message, boolean overlay) {
        for (GameMessageListener listener : GAME)
            listener.onGameMessage(message, overlay);
    }

    public static @Nullable ClientTooltipComponent tooltip(TooltipComponent data) {
        for (Function<TooltipComponent, @Nullable ClientTooltipComponent> factory : TOOLTIPS) {
            ClientTooltipComponent component = factory.apply(data);

            if (component != null)
                return component;
        }

        return null;
    }

    public static KeyMapping[] withKeys(KeyMapping[] vanilla) {
        keysAdded = true;

        List<KeyMapping> merged = new ArrayList<>(List.of(vanilla));

        for (KeyMapping key : KEYS) {
            if (!merged.contains(key))
                merged.add(key);
        }

        return merged.toArray(KeyMapping[]::new);
    }

    @FunctionalInterface
    public interface GameMessageListener {

        void onGameMessage(Component message, boolean overlay);
    }
}
