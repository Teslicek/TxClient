package com.teslicek.txoptimizations;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import org.jspecify.annotations.Nullable;

public final class UrgentWork {

    private static final int             HELPERS       = 3;
    private static final long            WAITING_NANOS = 2_000_000L;
    private static final ExecutorService EXECUTOR      = Executors.newFixedThreadPool(HELPERS, Thread.ofPlatform().name("TxOptimizations Helper ", 1L).daemon().priority(Thread.MAX_PRIORITY).factory());

    private final int           count;
    private final IntConsumer   action;
    private final AtomicInteger claimed  = new AtomicInteger();
    private final AtomicInteger finished = new AtomicInteger();

    private volatile @Nullable Throwable failure;

    private UrgentWork(int count, IntConsumer action) {
        this.count  = count;
        this.action = action;
    }

    public static void forEach(int count, IntConsumer action, Runnable whileWaiting) {
        UrgentWork work = new UrgentWork(count, action);

        for (int helper = 1; helper < count && helper <= HELPERS; helper ++)
            EXECUTOR.execute(work::run);

        work.run();
        work.await(whileWaiting);
    }

    private void run() {
        for (int index = this.claimed.getAndIncrement(); index < this.count; index = this.claimed.getAndIncrement()) {
            try {
                this.action.accept(index);
            } catch (Throwable throwable) {
                this.failure = throwable;
            } finally {
                this.finished.incrementAndGet();
            }
        }
    }

    private void await(Runnable whileWaiting) {
        long deadline = System.nanoTime() + WAITING_NANOS;

        while (this.finished.get() < this.count) {
            Thread.onSpinWait();

            if (System.nanoTime() < deadline)
                continue;

            whileWaiting.run();
            deadline = System.nanoTime() + WAITING_NANOS;
        }

        if (this.failure != null)
            throw new IllegalStateException("Urgent work failed on a helper thread", this.failure);
    }
}
