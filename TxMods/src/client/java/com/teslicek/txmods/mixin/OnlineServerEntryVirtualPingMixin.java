package com.teslicek.txmods.mixin;

import com.mojang.logging.LogUtils;
import com.teslicek.txmods.serverlist.PingSlots;
import com.teslicek.txmods.serverlist.ServerPing;
import java.net.UnknownHostException;
import java.util.concurrent.ThreadFactory;
import net.minecraft.DefaultUncaughtExceptionHandler;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.multiplayer.ServerSelectionList$OnlineServerEntry")
public abstract class OnlineServerEntryVirtualPingMixin implements ServerPing {

    @Unique
    private static final ThreadFactory PINGERS = Thread.ofVirtual()
        .name("Server Pinger #", 0)
        .uncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LogUtils.getLogger()))
        .factory();
    @Unique
    private static final Component CANT_RESOLVE_TEXT = Component.translatable("multiplayer.status.cannot_resolve").withColor(-65536);
    @Unique
    private static final Component CANT_CONNECT_TEXT = Component.translatable("multiplayer.status.cannot_connect").withColor(-65536);

    @Shadow
    @Final
    private JoinMultiplayerScreen screen;

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    @Final
    private ServerData serverData;

    @Shadow
    public abstract void updateServerList();

    @Shadow
    private void refreshStatus() {
        throw new AssertionError("Mixin shadow");
    }

    @Inject(method = "extractContent", at = @At("HEAD"))
    private void txmods$pingBeforeVanilla(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
        this.txmods$startPing();
    }

    @Override
    public void txmods$startPing() {
        if (this.serverData.state() != ServerData.State.INITIAL)
            return;

        this.serverData.setState(ServerData.State.PINGING);
        this.serverData.motd   = CommonComponents.EMPTY;
        this.serverData.status = CommonComponents.EMPTY;

        int generation = PingSlots.generation();

        PINGERS.newThread(() -> this.txmods$ping(generation)).start();
    }

    @Unique
    private void txmods$ping(int generation) {
        if (!PingSlots.acquire(generation))
            return;

        try {
            this.txmods$sendPing();
            PingSlots.awaitResult(this.serverData, generation);
        } finally {
            PingSlots.release();
        }
    }

    @Unique
    private void txmods$sendPing() {
        try {
            this.screen.getPinger().pingServer(this.serverData, () -> this.minecraft.execute(this::updateServerList), () -> {
                this.serverData.setState(this.serverData.protocol == SharedConstants.getCurrentVersion().protocolVersion() ? ServerData.State.SUCCESSFUL : ServerData.State.INCOMPATIBLE);
                this.minecraft.execute(this::refreshStatus);
            }, EventLoopGroupHolder.remote(this.minecraft.options.useNativeTransport()));
        } catch (UnknownHostException exception) {
            this.serverData.setState(ServerData.State.UNREACHABLE);
            this.serverData.motd = CANT_RESOLVE_TEXT;
            this.minecraft.execute(this::refreshStatus);
        } catch (Exception exception) {
            this.serverData.setState(ServerData.State.UNREACHABLE);
            this.serverData.motd = CANT_CONNECT_TEXT;
            this.minecraft.execute(this::refreshStatus);
        }
    }
}
