package com.teslicek.txmods.ui;

import com.teslicek.txmods.mixin.PauseScreenAccess;
import com.teslicek.txmods.modlist.ModListButtons;
import java.net.URI;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.social.SocialInteractionsScreen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.ServerLinks;
import net.minecraft.server.dialog.Dialog;
import net.minecraft.server.dialog.Dialogs;
import net.minecraft.util.CommonLinks;

public final class ClassicPauseMenu {

    public static final int HALF_BUTTON_WIDTH = 98;

    public static final int FULL_BUTTON_WIDTH = 204;

    private ClassicPauseMenu() {
    }

    public static LayoutElement replaceIconRow(
        PauseScreen screen,
        PauseScreenAccess access,
        GridLayout.RowHelper rows,
        LayoutElement iconRow
    ) {
        Optional<? extends Holder<Dialog>> customAdditions = access.txmods$getCustomAdditions();

        if (customAdditions.isEmpty())
            addFeedbackOrModsRow(screen, rows);
        else
            addCustomAdditionRow(screen, access, rows, customAdditions.get());

        return iconRow;
    }

    private static void addFeedbackOrModsRow(PauseScreen screen, GridLayout.RowHelper rows) {
        if (ModListButtons.addPauseButton(screen, rows, true))
            return;

        addFeedbackButtons(screen, rows);
    }

    public static boolean isVanillaFullWidthOptionsButton(LayoutElement element) {
        if (!(element instanceof Button button))
            return false;

        if (button.getWidth() < FULL_BUTTON_WIDTH)
            return false;

        if (!(button.getMessage().getContents() instanceof TranslatableContents translatable))
            return false;

        return translatable.getKey().equals("menu.options");
    }

    public static void addMultiplayerOptionsRow(
        PauseScreen screen,
        PauseScreenAccess access,
        GridLayout.RowHelper rows
    ) {
        Minecraft client = Minecraft.getInstance();

        rows.addChild(access.txmods$openScreenButton(
            Component.translatable("menu.options"),
            () -> new OptionsScreen(screen, client.options)
        ));

        rows.addChild(access.txmods$openScreenButton(
            Component.translatable("menu.playerReporting"),
            () -> new SocialInteractionsScreen(screen)
        ));
    }

    private static void addCustomAdditionRow(
        PauseScreen screen,
        PauseScreenAccess access,
        GridLayout.RowHelper rows,
        Holder<Dialog> dialog
    ) {
        if (!ModListButtons.addPauseButton(screen, rows, false)) {
            rows.addChild(access.txmods$openScreenButton(
                Component.translatable("menu.feedback"),
                () -> new ClassicPauseFeedbackScreen(screen)
            ));
        }

        Minecraft client = Minecraft.getInstance();
        Component title = pauseMenuAdditionTitle(client, dialog);

        rows.addChild(
            Button.builder(title, button -> client.player.connection.showDialog(dialog, screen))
                .width(HALF_BUTTON_WIDTH)
                .tooltip(Tooltip.create(Component.translatable("menu.custom_options.tooltip")))
                .build()
        );
    }

    public static void addFeedbackButtons(Screen screen, GridLayout.RowHelper rows) {
        URI feedbackUri = SharedConstants.getCurrentVersion().stable()
            ? CommonLinks.RELEASE_FEEDBACK
            : CommonLinks.SNAPSHOT_FEEDBACK;

        rows.addChild(openLinkButton(screen, Component.translatable("menu.sendFeedback"), feedbackUri));

        Button reportBugs = openLinkButton(screen, Component.translatable("menu.reportBugs"), CommonLinks.SNAPSHOT_BUGS_FEEDBACK);
        reportBugs.active = !SharedConstants.getCurrentVersion().dataVersion().isSideSeries();

        rows.addChild(reportBugs);
    }

    private static Component pauseMenuAdditionTitle(Minecraft client, Holder<Dialog> dialog) {
        Component externalTitle = dialog.value().common().computeExternalTitle();

        if (!dialog.is(Dialogs.SERVER_LINKS))
            return externalTitle;

        ServerLinks serverLinks = client.player.connection.serverLinks();

        if (serverLinks.entries().size() != 1)
            return externalTitle;

        return serverLinks.entries().getFirst().displayName();
    }

    private static Button openLinkButton(Screen screen, Component text, URI uri) {
        return Button.builder(text, ConfirmLinkScreen.confirmLink(screen, uri))
            .width(HALF_BUTTON_WIDTH)
            .build();
    }
}
