package com.teslicek.txmods.mixin;

import com.teslicek.txmods.serverlist.ServerPing;
import java.util.List;
import net.minecraft.client.gui.screens.multiplayer.ServerSelectionList;
import net.minecraft.client.multiplayer.ServerList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerSelectionList.class)
public abstract class ServerSelectionListPingAllMixin {

    @Shadow
    @Final
    private List<? extends ServerPing> onlineServers;

    @Inject(method = "updateOnlineServers", at = @At("TAIL"))
    private void txmods$pingEveryServer(ServerList servers, CallbackInfo ci) {
        for (ServerPing entry : this.onlineServers)
            entry.txmods$startPing();
    }
}
