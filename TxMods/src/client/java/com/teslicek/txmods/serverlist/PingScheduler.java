package com.teslicek.txmods.serverlist;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import net.minecraft.DefaultUncaughtExceptionHandler;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;

public final class PingScheduler {

    private static final int  BACKGROUND_PINGS     = 24;
    private static final long RESULT_TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(5);
    private static final long POLL_MILLIS          = 10L;

    private static final ThreadFactory PINGERS = Thread.ofVirtual()
        .name("Server Pinger #", 0)
        .uncaughtExceptionHandler(new DefaultUncaughtExceptionHandler(LogUtils.getLogger()))
        .factory();
    private static final Semaphore BACKGROUND_SLOTS = new Semaphore(BACKGROUND_PINGS, true);

    private static volatile int generation;

    private PingScheduler() {
    }

    public static void pingNow(ServerPing server) {
        if (!claim(server.txmods$serverData()))
            return;

        PINGERS.newThread(server::txmods$sendPing).start();
    }

    public static void pingInBackground(List<? extends ServerPing> servers) {
        int listGeneration = ++ generation;

        PINGERS.newThread(() -> backgroundPass(List.copyOf(servers), listGeneration)).start();
    }

    public static void cancelBackground() {
        generation ++;
    }

    private static void backgroundPass(List<ServerPing> servers, int listGeneration) {
        for (ServerPing server : servers) {
            if (listGeneration != generation)
                return;

            if (server.txmods$serverData().state() != ServerData.State.INITIAL)
                continue;

            BACKGROUND_SLOTS.acquireUninterruptibly();

            if (listGeneration != generation || !claim(server.txmods$serverData())) {
                BACKGROUND_SLOTS.release();
                continue;
            }

            PINGERS.newThread(() -> {
                try {
                    server.txmods$sendPing();
                    awaitResult(server.txmods$serverData(), listGeneration);
                } finally {
                    BACKGROUND_SLOTS.release();
                }
            }).start();
        }
    }

    private static boolean claim(ServerData server) {
        synchronized (server) {
            if (server.state() != ServerData.State.INITIAL)
                return false;

            server.setState(ServerData.State.PINGING);
            server.motd   = CommonComponents.EMPTY;
            server.status = CommonComponents.EMPTY;

            return true;
        }
    }

    private static void awaitResult(ServerData server, int listGeneration) {
        long deadline = System.nanoTime() + RESULT_TIMEOUT_NANOS;

        while (server.state() == ServerData.State.PINGING && listGeneration == generation && System.nanoTime() < deadline) {
            try {
                Thread.sleep(POLL_MILLIS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}
