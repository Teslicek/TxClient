package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.serverlist.PingScheduler;
import com.teslicek.txmods.serverlist.PublicServerList;
import com.teslicek.txmods.serverlist.PublicServers;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.layouts.LinearLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(JoinMultiplayerScreen.class)
public abstract class JoinMultiplayerScreenPublicTabMixin extends Screen {

    @Unique
    private static final Component YOUR_SERVERS = Component.translatable("txmods.multiplayer.your_servers");
    @Unique
    private static final Component ALL_SERVERS = Component.translatable("txmods.multiplayer.all_servers");
    @Unique
    private static final Component SEARCH = Component.translatable("txmods.multiplayer.search");
    @Unique
    private static final int TAB_WIDTH = 100;
    @Unique
    private static final int SEARCH_WIDTH = 150;
    @Unique
    private static final int ROW_HEIGHT = 20;
    @Unique
    private static final int FLUSH_INTERVAL_TICKS = 20;

    @Shadow
    protected ServerSelectionList serverSelectionList;

    @Shadow
    private ServerList servers;

    @Unique
    private ServerList txmods$yourServers;

    @Unique
    private boolean txmods$publicPingsReset;

    @Unique
    private boolean txmods$tabs;

    @Unique
    private int txmods$ticksSinceFlush;

    @Unique
    private Button txmods$yourServersTab;

    @Unique
    private Button txmods$allServersTab;

    @Unique
    private EditBox txmods$search;

    protected JoinMultiplayerScreenPublicTabMixin(Component title) {
        super(title);
    }

    @Redirect(method = "init", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/layouts/HeaderAndFooterLayout;addTitleHeader(Lnet/minecraft/network/chat/Component;Lnet/minecraft/client/gui/Font;)V"))
    private void txmods$addTabHeader(HeaderAndFooterLayout layout, Component title, Font font) {
        this.txmods$tabs = TxModsConfig.enabled(Tweak.PUBLIC_SERVER_LIST);

        if (!this.txmods$tabs) {
            layout.addTitleHeader(title, font);
            return;
        }

        PublicServers.preload();

        LinearLayout row = layout.addToHeader(LinearLayout.horizontal().spacing(4));

        this.txmods$yourServersTab = row.addChild(Button.builder(YOUR_SERVERS, button -> this.txmods$showTab(false)).width(TAB_WIDTH).build());
        this.txmods$allServersTab  = row.addChild(Button.builder(ALL_SERVERS, button -> this.txmods$showTab(true)).width(TAB_WIDTH).build());
        this.txmods$search         = row.addChild(new EditBox(font, SEARCH_WIDTH, ROW_HEIGHT, SEARCH));

        this.txmods$search.setHint(SEARCH);
        this.txmods$search.setValue(PublicServers.query());
        this.txmods$search.setResponder(this::txmods$search);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void txmods$applyTab(CallbackInfo ci) {
        if (!this.txmods$tabs)
            return;

        this.txmods$yourServers = this.servers;
        this.txmods$showTab(PublicServers.isShowingAll());
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void txmods$flushPublicServers(CallbackInfo ci) {
        if (!this.txmods$tabs)
            return;

        this.txmods$ticksSinceFlush ++;

        if (this.txmods$ticksSinceFlush < FLUSH_INTERVAL_TICKS)
            return;

        this.txmods$ticksSinceFlush = 0;
        PublicServers.flush();
    }

    @Inject(method = "removed", at = @At("TAIL"))
    private void txmods$flushOnClose(CallbackInfo ci) {
        PingScheduler.cancelBackground();

        if (!this.txmods$tabs)
            return;

        this.txmods$publicPingsReset = false;
        PublicServers.flush();
    }

    @Unique
    private void txmods$showTab(boolean showAll) {
        PublicServers.setShowingAll(showAll);

        this.txmods$yourServersTab.active = showAll;
        this.txmods$allServersTab.active  = !showAll;
        this.txmods$search.visible        = showAll;
        this.servers                      = showAll ? this.txmods$publicServers() : this.txmods$yourServers;

        this.txmods$refreshList();
    }

    @Unique
    private void txmods$search(String value) {
        PublicServers.setQuery(value);

        if (!PublicServers.isShowingAll())
            return;

        this.txmods$refreshList();
    }

    @Unique
    private void txmods$refreshList() {
        this.serverSelectionList.setSelected(null);
        this.serverSelectionList.updateOnlineServers(PublicServers.isShowingAll() ? PublicServers.matching(this.servers) : this.servers);
        this.serverSelectionList.setScrollAmount(0.0);
    }

    @Unique
    private PublicServerList txmods$publicServers() {
        PublicServerList publicServers = PublicServers.list();

        if (!this.txmods$publicPingsReset) {
            PublicServers.resetPings(publicServers);
            this.txmods$publicPingsReset = true;
        }

        return publicServers;
    }
}
