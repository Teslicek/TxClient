package com.teslicek.txmods.serverlist;

import net.minecraft.client.multiplayer.ServerData;

public interface ServerPing {

    ServerData txmods$serverData();

    void txmods$sendPing();
}
