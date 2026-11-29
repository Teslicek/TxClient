package com.teslicek.txversionspoof;

@FunctionalInterface
public interface PacketRewriter {

    void rewrite(PacketContext context);
}
