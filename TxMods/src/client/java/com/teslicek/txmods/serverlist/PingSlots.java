package com.teslicek.txmods.serverlist;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.multiplayer.ServerData;

public final class PingSlots {

    private static final int  MAX_CONCURRENT_PINGS = 512;
    private static final long RESULT_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(5);
    private static final long POLL_MILLIS          = 10L;

    private static final Semaphore SLOTS = new Semaphore(MAX_CONCURRENT_PINGS, true);

    private static volatile int generation;

    private PingSlots() {
    }

    public static int generation() {
        return generation;
    }

    public static void cancelWaiting() {
        generation ++;
    }

    public static boolean acquire(int pingGeneration) {
        SLOTS.acquireUninterruptibly();

        if (pingGeneration == generation)
            return true;

        SLOTS.release();
        return false;
    }

    public static void release() {
        SLOTS.release();
    }

    public static void awaitResult(ServerData server, int pingGeneration) {
        long deadline = System.nanoTime() + RESULT_TIMEOUT_NANOS;

        while (server.state() == ServerData.State.PINGING && pingGeneration == generation && System.nanoTime() < deadline) {
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
