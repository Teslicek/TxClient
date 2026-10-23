package com.teslicek.txmods.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxFullbrightClient;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.offhandplace.OffhandPlaceClicker;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogConnectionAccess;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.dialog.DialogScreens;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.ServerLinks;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.CommonButtonData;
import net.minecraft.server.dialog.CommonDialogData;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.DialogAction;
import net.minecraft.server.dialog.Input;
import net.minecraft.server.dialog.MultiActionDialog;
import net.minecraft.server.dialog.action.CustomAll;
import net.minecraft.server.dialog.input.BooleanInput;
import net.minecraft.server.dialog.input.NumberRangeInput;
import org.jspecify.annotations.Nullable;

public final class TxModsSettingsDialog {

    private static final Identifier SAVE_ID      = Identifier.fromNamespaceAndPath("txmods", "settings");
    private static final String     MIN_CPS      = "min_cps";
    private static final String     MAX_CPS      = "max_cps";
    private static final int        SLIDER_WIDTH = 200;

    private static KeyMapping settingsKey;

    private TxModsSettingsDialog() {
    }

    public static void register() {
        settingsKey = TxModsClient.key("key.txmods.offhand_place_clicker", InputConstants.UNKNOWN.getValue());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settingsKey.consumeClick())
                open(client.gui.screen());
        });
    }

    public static void open(@Nullable Screen previous) {
        DialogScreen<?> screen = DialogScreens.createFromData(buildDialog(), previous, new LocalAccess());

        if (screen == null)
            throw new IllegalStateException("Failed to create TxMods settings dialog screen");

        Minecraft.getInstance().gui.setScreen(screen);
    }

    private static Dialog buildDialog() {
        List<Input> inputs = new ArrayList<>();

        for (Tweak tweak : Tweak.values())
            inputs.add(new Input(tweak.id(), new BooleanInput(tweak.label(), TxModsConfig.enabled(tweak), "true", "false")));

        inputs.add(cpsSlider(MIN_CPS, "txmods.settings.min_cps", TxModsConfig.offhandPlaceClickerMinCps()));
        inputs.add(cpsSlider(MAX_CPS, "txmods.settings.max_cps", TxModsConfig.offhandPlaceClickerMaxCps()));

        CommonDialogData common = new CommonDialogData(
                Component.translatable("txmods.settings.title"),
                Optional.empty(),
                true,
                true,
                DialogAction.CLOSE,
                List.of(),
                inputs
        );

        ActionButton done = new ActionButton(
                new CommonButtonData(CommonComponents.GUI_DONE, 150),
                Optional.of(new CustomAll(SAVE_ID, Optional.empty()))
        );

        return new MultiActionDialog(common, List.of(done), Optional.empty(), 1);
    }

    private static Input cpsSlider(String key, String label, int value) {
        return new Input(
                key,
                new NumberRangeInput(
                        SLIDER_WIDTH,
                        Component.translatable(label),
                        "options.generic_value",
                        new NumberRangeInput.RangeInfo(
                                TxModsConfig.OFFHAND_MIN_CPS,
                                TxModsConfig.OFFHAND_MAX_CPS,
                                Optional.of((float) value),
                                Optional.of(1.0F)
                        )
                )
        );
    }

    private static void applyPayload(Tag payload) {
        if (!(payload instanceof CompoundTag tag))
            throw new IllegalStateException("TxMods settings dialog payload was not a compound tag: " + payload);

        Map<Tweak, Boolean> tweaks = new EnumMap<>(Tweak.class);

        for (Tweak tweak : Tweak.values())
            tweaks.put(tweak, tag.getBoolean(tweak.id()).orElseThrow(() -> new IllegalStateException("TxMods settings dialog payload has no switch for " + tweak.id() + ": " + tag)));

        int minCps = Math.round(tag.getFloat(MIN_CPS).orElseThrow(() -> new IllegalStateException("TxMods settings dialog payload has no " + MIN_CPS + ": " + tag)));
        int maxCps = Math.round(tag.getFloat(MAX_CPS).orElseThrow(() -> new IllegalStateException("TxMods settings dialog payload has no " + MAX_CPS + ": " + tag)));

        Minecraft client             = Minecraft.getInstance();
        boolean   fullbrightBefore   = TxModsConfig.fullbright();
        boolean   blockOutlineBefore = TxModsConfig.blockOutlines();

        TxModsConfig.applySettings(tweaks, minCps, maxCps);
        OffhandPlaceClicker.onConfigChanged();

        if (!fullbrightBefore && TxModsConfig.fullbright())
            TxFullbrightClient.requestRefill();

        if (!TxModsConfig.enabled(Tweak.FREECAM))
            Freecam.onSessionEnd(client);

        if (blockOutlineBefore != TxModsConfig.blockOutlines())
            client.reloadResourcePacks();
    }

    private static final class LocalAccess implements DialogConnectionAccess {

        @Override
        public void disconnect(Component message) {
        }

        @Override
        public void runCommand(String command, @Nullable Screen activeScreen) {
            throw new UnsupportedOperationException("TxMods settings dialog has no command actions: " + command);
        }

        @Override
        public void openDialog(Holder<Dialog> dialog, @Nullable Screen activeScreen) {
            DialogScreen<?> screen = DialogScreens.createFromData(dialog.value(), activeScreen, this);

            if (screen == null)
                throw new IllegalStateException("Failed to reopen TxMods settings dialog");

            Minecraft.getInstance().gui.setScreen(screen);
        }

        @Override
        public void sendCustomAction(Identifier id, Optional<Tag> payload) {
            if (!SAVE_ID.equals(id))
                throw new IllegalStateException("Unexpected dialog action id: " + id);

            if (payload.isEmpty())
                throw new IllegalStateException("TxMods settings dialog action had no payload");

            applyPayload(payload.get());
        }

        @Override
        public ServerLinks serverLinks() {
            return ServerLinks.EMPTY;
        }
    }
}
