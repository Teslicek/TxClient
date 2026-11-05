package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.serverlist.PingScheduler;
import com.teslicek.txmods.serverlist.PublicServers;
import com.teslicek.txmods.serverlist.ServerPing;
import java.net.UnknownHostException;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.multiplayer.ServerSelectionList$OnlineServerEntry")
public abstract class ServerSelectionListOnlineServerEntryMixin implements ServerPing {

    @Unique
    private static final Set<Identifier> MOVE_SPRITES = Set.of(
        Identifier.withDefaultNamespace("server_list/move_up"),
        Identifier.withDefaultNamespace("server_list/move_up_highlighted"),
        Identifier.withDefaultNamespace("server_list/move_down"),
        Identifier.withDefaultNamespace("server_list/move_down_highlighted"));

    @Inject(method = "swap", at = @At("HEAD"), cancellable = true)
    private void txmods$keepFilteredOrder(int currentIndex, int newIndex, CallbackInfo ci) {
        if (TxModsConfig.enabled(Tweak.PUBLIC_SERVER_LIST) && PublicServers.isFiltering())
            ci.cancel();
    }

    @WrapWithCondition(method = "extractContent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V"))
    private boolean txmods$hideFilteredMoveArrows(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int width, int height) {
        return !TxModsConfig.enabled(Tweak.PUBLIC_SERVER_LIST) || !PublicServers.isFiltering() || !MOVE_SPRITES.contains(sprite);
    }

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

    @Unique
    private boolean txmods$pingAnimationShown;

    @Shadow
    public abstract void updateServerList();

    @Shadow
    private void refreshStatus() {
        throw new AssertionError("Mixin shadow");
    }

    @Inject(method = "extractContent", at = @At("HEAD"))
    private void txmods$pingWhenShown(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick, CallbackInfo ci) {
        PingScheduler.pingNow(this);

        if (this.serverData.state() == ServerData.State.PINGING) {
            this.txmods$pingAnimationShown = true;

            return;
        }

        if (!this.txmods$pingAnimationShown)
            return;

        this.txmods$pingAnimationShown = false;
        this.refreshStatus();
    }

    @ModifyExpressionValue(method = "extractContent", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ServerData;state()Lnet/minecraft/client/multiplayer/ServerData$State;", ordinal = 0))
    private ServerData.State txmods$skipVanillaPing(ServerData.State state) {
        return ServerData.State.PINGING;
    }

    @Override
    public ServerData txmods$serverData() {
        return this.serverData;
    }

    @Override
    public void txmods$sendPing() {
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
