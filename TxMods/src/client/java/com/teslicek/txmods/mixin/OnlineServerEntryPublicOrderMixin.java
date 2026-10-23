package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.serverlist.PublicServers;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.screens.multiplayer.ServerSelectionList$OnlineServerEntry")
public abstract class OnlineServerEntryPublicOrderMixin {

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
}
