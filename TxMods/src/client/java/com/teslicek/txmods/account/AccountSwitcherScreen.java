package com.teslicek.txmods.account;

import com.mojang.logging.LogUtils;
import com.teslicek.txmods.TxModsConfig;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineTextWidget;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class AccountSwitcherScreen extends Screen {

    public static final Component TITLE = Component.translatable("txmods.account_switcher.title");

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final SystemToast.SystemToastId SWITCH_TOAST = new SystemToast.SystemToastId();

    private static final int BAND_HEIGHT     = HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;
    private static final int ENTRY_HEIGHT    = 20;
    private static final int EXTRA_ROW_WIDTH = 60;
    private static final int TEXT_PADDING    = 6;
    private static final int FONT_HEIGHT     = 9;
    private static final int FOOTER_SPACING  = 8;
    private static final int FOOTER_BUTTON   = 150;
    private static final int MESSAGE_MARGIN  = 40;

    private static final int COLOR_NAME    = 0xFFFFFFFF;
    private static final int COLOR_CURRENT = 0xFF55FF55;
    private static final int COLOR_STATUS  = 0xFFA0A0A0;
    private static final int COLOR_EXPIRED = 0xFFFF5555;

    private final Screen parent;

    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    private final List<LauncherAccount> accounts;

    private final @Nullable Component loadError;

    private @Nullable AccountList list;

    private @Nullable Button useButton;

    public AccountSwitcherScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;

        List<LauncherAccount> loaded = List.of();
        Component error = null;

        try {
            loaded = LauncherAccounts.read(TxModsConfig.launcherAccountsFile());
        }
        catch (RuntimeException failure) {
            LOGGER.error("TxMods account switcher could not read the launcher accounts file", failure);
            error = Component.literal(failure.toString()).withStyle(ChatFormatting.RED);
        }

        this.accounts  = loaded;
        this.loadError = error;
    }

    @Override
    protected void init() {
        list      = null;
        useButton = null;

        layout.addTitleHeader(TITLE, font);

        if (loadError != null)
            addMessage(loadError);
        else if (accounts.isEmpty())
            addMessage(Component.translatable("txmods.account_switcher.empty"));
        else
            list = layout.addToContents(new AccountList(minecraft));

        LinearLayout footer = layout.addToFooter(LinearLayout.horizontal().spacing(FOOTER_SPACING));

        if (list != null) {
            useButton = footer.addChild(
                Button.builder(Component.translatable("txmods.account_switcher.use"), button -> useSelected())
                    .width(FOOTER_BUTTON)
                    .build());
        }

        footer.addChild(
            Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .width(FOOTER_BUTTON)
                .build());

        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
        refreshUseButton();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();

        if (list != null)
            list.updateSize(width, layout);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private void addMessage(Component message) {
        layout.addToContents(new MultiLineTextWidget(message, font)
            .setMaxWidth(width - MESSAGE_MARGIN)
            .setCentered(true));
    }

    private void refreshUseButton() {
        if (useButton == null)
            return;

        useButton.active = list != null && list.getSelected() != null;
    }

    private void useSelected() {
        if (list == null || list.getSelected() == null)
            throw new IllegalStateException("Account switcher confirmed without a selected account");

        LauncherAccount account = list.getSelected().account;

        AccountSwitcher.apply(minecraft, account);

        SystemToast.add(
            minecraft.gui.toastManager(),
            SWITCH_TOAST,
            TITLE,
            Component.translatable("txmods.account_switcher.switched", account.name()));

        minecraft.gui.setScreen(parent);
    }

    private final class AccountList extends ObjectSelectionList<AccountEntry> {

        AccountList(Minecraft client) {
            super(client, AccountSwitcherScreen.this.width, AccountSwitcherScreen.this.height - BAND_HEIGHT * 2, BAND_HEIGHT, ENTRY_HEIGHT);

            User user   = client.getUser();
            Instant now = Instant.now();

            for (LauncherAccount account : accounts) {
                AccountEntry entry = new AccountEntry(account, user, now);

                addEntry(entry);

                if (account.isCurrent(user))
                    setSelected(entry);
            }

            if (getSelected() != null)
                centerScrollOn(getSelected());
        }

        @Override
        public int getRowWidth() {
            return super.getRowWidth() + EXTRA_ROW_WIDTH;
        }
    }

    private final class AccountEntry extends ObjectSelectionList.Entry<AccountEntry> {

        private final LauncherAccount account;

        private final Component name;

        private final int nameColor;

        private final Component status;

        private final int statusColor;

        AccountEntry(LauncherAccount account, User user, Instant now) {
            this.account   = account;
            this.name      = Component.literal(account.name());
            this.nameColor = account.isCurrent(user) ? COLOR_CURRENT : COLOR_NAME;

            if (account.expiresAt().isEmpty()) {
                this.status      = Component.literal(account.type());
                this.statusColor = COLOR_STATUS;
            }
            else if (account.expired(now)) {
                this.status      = Component.translatable("txmods.account_switcher.status.expired");
                this.statusColor = COLOR_EXPIRED;
            }
            else {
                this.status      = remainingStatus(Duration.between(now, account.expiresAt().get()));
                this.statusColor = COLOR_STATUS;
            }
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
            int textY = getContentYMiddle() - FONT_HEIGHT / 2;

            graphics.text(font, name, getContentX() + TEXT_PADDING, textY, nameColor);
            graphics.text(font, status, getContentRight() - TEXT_PADDING - font.width(status), textY, statusColor);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            list.setSelected(this);
            refreshUseButton();

            if (doubleClick)
                useSelected();

            return super.mouseClicked(event, doubleClick);
        }

        @Override
        public Component getNarration() {
            return Component.translatable("narrator.select", name);
        }
    }

    private static Component remainingStatus(Duration left) {
        return left.toHours() > 0
            ? Component.translatable("txmods.account_switcher.status.hours", left.toHours())
            : Component.translatable("txmods.account_switcher.status.minutes", Math.max(left.toMinutes(), 1));
    }
}
