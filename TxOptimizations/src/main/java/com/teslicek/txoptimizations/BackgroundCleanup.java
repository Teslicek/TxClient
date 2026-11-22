package com.teslicek.txoptimizations;

import com.mojang.logging.LogUtils;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;

public final class BackgroundCleanup {

    private static final Logger                     LOGGER   = LogUtils.getLogger();
    private static final AtomicReference<Throwable> FAILURE  = new AtomicReference<>();
    private static final ExecutorService            EXECUTOR = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "TxOptimizations background cleanup");

        thread.setDaemon(true);

        return thread;
    });

    private BackgroundCleanup() {
    }

    public static void run(Runnable task) {
        Throwable thrown = FAILURE.getAndSet(null);

        if (thrown != null)
            throw new IllegalStateException("A background cleanup task failed", thrown);

        EXECUTOR.execute(() -> runCaught(task));
    }

    private static void runCaught(Runnable task) {
        try {
            task.run();
        } catch (Throwable thrown) {
            LOGGER.error("A background cleanup task failed", thrown);
            FAILURE.compareAndSet(null, thrown);
        }
    }
}
