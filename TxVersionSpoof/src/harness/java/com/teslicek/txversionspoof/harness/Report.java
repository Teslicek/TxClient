package com.teslicek.txversionspoof.harness;

import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.protocol.Packet;

final class Report {

    private final Map<String, Integer>             received     = new TreeMap<>();
    private final CompletableFuture<String>        disconnected = new CompletableFuture<>();

    synchronized void received(ConnectionProtocol protocol, Packet<?> packet) {
        this.received.merge(protocol.id() + " " + packet.type().id(), 1, Integer::sum);
    }

    void disconnected(ConnectionProtocol protocol, DisconnectionDetails details) {
        this.disconnected.complete(protocol.id() + ": " + details.reason().getString());
    }

    CompletableFuture<String> disconnection() {
        return this.disconnected;
    }

    synchronized void print() {
        this.received.forEach((type, count) -> System.out.println("[harness] received " + count + " x " + type));
    }
}
