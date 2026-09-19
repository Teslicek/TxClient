package com.teslicek.txmods.offhandplace;

import com.teslicek.txmods.TxModsConfig;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public final class OffhandPlaceClickerDialog {

    private static final Identifier SAVE_ID = Identifier.fromNamespaceAndPath("txmods", "offhand_place_clicker");

    private OffhandPlaceClickerDialog() {
    }

    public static void open(@Nullable Screen previous) {
        Dialog dialog = buildDialog();
        DialogScreen<?> screen = DialogScreens.createFromData(dialog, previous, new LocalAccess());

        if (screen == null)
            throw new IllegalStateException("Failed to create offhand place clicker dialog screen");

        Minecraft.getInstance().gui.setScreen(screen);
    }

    private static Dialog buildDialog() {
        float min = TxModsConfig.offhandPlaceClickerMinCps();
        float max = TxModsConfig.offhandPlaceClickerMaxCps();

        CommonDialogData common = new CommonDialogData(
                Component.translatable("txmods.offhand_place_clicker.dialog.title"),
                Optional.empty(),
                true,
                true,
                DialogAction.CLOSE,
                List.of(),
                List.of(
                        new Input(
                                "enabled",
                                new BooleanInput(
                                        Component.translatable("txmods.offhand_place_clicker.dialog.enabled"),
                                        TxModsConfig.offhandPlaceClickerEnabled(),
                                        "true",
                                        "false"
                                )
                        ),
                        new Input(
                                "min_cps",
                                new NumberRangeInput(
                                        200,
                                        Component.translatable("txmods.offhand_place_clicker.dialog.min_cps"),
                                        "options.generic_value",
                                        new NumberRangeInput.RangeInfo(
                                                TxModsConfig.OFFHAND_MIN_CPS,
                                                TxModsConfig.OFFHAND_MAX_CPS,
                                                Optional.of(min),
                                                Optional.of(1.0F)
                                        )
                                )
                        ),
                        new Input(
                                "max_cps",
                                new NumberRangeInput(
                                        200,
                                        Component.translatable("txmods.offhand_place_clicker.dialog.max_cps"),
                                        "options.generic_value",
                                        new NumberRangeInput.RangeInfo(
                                                TxModsConfig.OFFHAND_MIN_CPS,
                                                TxModsConfig.OFFHAND_MAX_CPS,
                                                Optional.of(max),
                                                Optional.of(1.0F)
                                        )
                                )
                        )
                )
        );

        ActionButton done = new ActionButton(
                new CommonButtonData(CommonComponents.GUI_DONE, 150),
                Optional.of(new CustomAll(SAVE_ID, Optional.empty()))
        );

        return new MultiActionDialog(common, List.of(done), Optional.empty(), 1);
    }

    private static void applyPayload(Tag payload) {
        if (!(payload instanceof CompoundTag tag))
            throw new IllegalStateException("Offhand place clicker dialog payload was not a compound tag: " + payload);

        boolean enabled = tag.getBooleanOr("enabled", TxModsConfig.offhandPlaceClickerEnabled());
        int minCps = Math.round(tag.getFloatOr("min_cps", TxModsConfig.offhandPlaceClickerMinCps()));
        int maxCps = Math.round(tag.getFloatOr("max_cps", TxModsConfig.offhandPlaceClickerMaxCps()));

        minCps = Mth.clamp(minCps, TxModsConfig.OFFHAND_MIN_CPS, TxModsConfig.OFFHAND_MAX_CPS);
        maxCps = Mth.clamp(maxCps, TxModsConfig.OFFHAND_MIN_CPS, TxModsConfig.OFFHAND_MAX_CPS);

        TxModsConfig.applyOffhandPlaceClicker(enabled, minCps, maxCps);
        OffhandPlaceClicker.onConfigChanged();
    }

    private static final class LocalAccess implements DialogConnectionAccess {

        @Override
        public void disconnect(Component message) {
        }

        @Override
        public void runCommand(String command, @Nullable Screen activeScreen) {
        }

        @Override
        public void openDialog(Holder<Dialog> dialog, @Nullable Screen activeScreen) {
            DialogScreen<?> screen = DialogScreens.createFromData(dialog.value(), activeScreen, this);

            if (screen == null)
                throw new IllegalStateException("Failed to reopen offhand place clicker dialog");

            Minecraft.getInstance().gui.setScreen(screen);
        }

        @Override
        public void sendCustomAction(Identifier id, Optional<Tag> payload) {
            if (!SAVE_ID.equals(id))
                throw new IllegalStateException("Unexpected dialog action id: " + id);

            if (payload.isEmpty())
                throw new IllegalStateException("Offhand place clicker dialog action had no payload");

            applyPayload(payload.get());
        }

        @Override
        public ServerLinks serverLinks() {
            return ServerLinks.EMPTY;
        }
    }
}
