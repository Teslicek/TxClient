package com.teslicek.txmods.account;

import com.teslicek.txmods.mixin.ScreenAddWidgetInvoker;
import com.teslicek.txmods.mixin.TitleScreenAccountAccess;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class TitleScreenAccountIcon {

    private static final Identifier ICON = Identifier.fromNamespaceAndPath("txmods", "icon/account");

    private static final int BUTTON_SIZE = 20;

    private static final int SPRITE_SIZE = 15;

    private TitleScreenAccountIcon() {
    }

    public static void addToIconRow(TitleScreen screen) {
        TitleScreenAccountAccess access = (TitleScreenAccountAccess) screen;
        FriendsButton anchor = access.txmods$getFriends();

        if (anchor == null)
            throw new IllegalStateException("TxMods account switcher: title screen has no icon row anchor");

        int rowY = anchor.getY();
        List<AbstractWidget> iconRow = collectIconRow(screen, rowY);

        iconRow.add(createButton(screen));

        for (int index = 0; index < iconRow.size(); index++) {
            iconRow.get(index).setPosition(access.txmods$getHorizontalPosition(index + 1, iconRow.size(), BUTTON_SIZE), rowY);
        }
    }

    private static List<AbstractWidget> collectIconRow(TitleScreen screen, int rowY) {
        List<AbstractWidget> iconRow = new ArrayList<>();

        for (GuiEventListener child : screen.children()) {
            if (child instanceof AbstractWidget widget
                    && widget.getY() == rowY
                    && widget.getWidth() == BUTTON_SIZE
                    && widget.getHeight() == BUTTON_SIZE)
                iconRow.add(widget);
        }

        return iconRow;
    }

    private static SpriteIconButton createButton(TitleScreen screen) {
        Minecraft client = Minecraft.getInstance();

        SpriteIconButton button = SpriteIconButton.builder(
                AccountSwitcherScreen.TITLE,
                press -> client.gui.setScreen(new AccountSwitcherScreen(screen)),
                true)
            .width(BUTTON_SIZE)
            .sprite(ICON, SPRITE_SIZE, SPRITE_SIZE)
            .build();

        button.setTooltip(Tooltip.create(
            Component.translatable("txmods.account_switcher.tooltip", client.getUser().getName())));

        return ((ScreenAddWidgetInvoker) screen).txmods$addRenderableWidget(button);
    }
}
