package com.teslicek.txoptimizations.gpu;

import com.teslicek.txoptimizations.PresentThread;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.RenderWorker;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

public final class FrameWatch {

    public static final int LONG_MILLIS = 5;

    private static final long              LONG_NANOS   = LONG_MILLIS * 1_000_000L;
    private static final long              POLL_NANOS   = 1_000_000L;
    private static final long              REPEAT_NANOS = 20_000_000L;
    private static final int               SNAPSHOTS    = 8;
    private static final int               KEEP         = 8;
    private static final int               DEPTH        = 18;
    private static final DateTimeFormatter TIME         = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final List<Watched>     CAPTURED     = new ArrayList<>();

    private static volatile long    frameEnd;
    private static volatile boolean throttled;
    private static long             watchedStart;
    private static long             nextSnapshot;
    private static int              snapshots;
    private static StringBuilder    entry;

    private FrameWatch() {
    }

    public static void start() {
        Thread.ofPlatform().daemon().name("TxOptimizations Frame Watch").start(FrameWatch::watch);
    }

    public static void frameEnded(long now, boolean frameThrottled) {
        frameEnd  = now;
        throttled = frameThrottled;
    }

    public static String take() {
        synchronized (CAPTURED) {
            if (CAPTURED.isEmpty())
                return "";

            StringBuilder taken = new StringBuilder();

            CAPTURED.stream().sorted(Comparator.comparingLong(Watched::start)).forEach(watched -> taken.append(watched.text()));
            CAPTURED.clear();

            return taken.toString();
        }
    }

    private static void watch() {
        while (true) {
            LockSupport.parkNanos(POLL_NANOS);

            long start = frameEnd;

            if (entry != null && start != watchedStart)
                finish(start - watchedStart);

            if (start == 0L || throttled)
                continue;

            long running = System.nanoTime() - start;

            if (entry == null && start != watchedStart && running >= LONG_NANOS)
                begin(start, running);
            else if (entry != null && snapshots < SNAPSHOTS && running >= nextSnapshot)
                snapshot(running);
        }
    }

    private static void begin(long start, long running) {
        watchedStart = start;
        nextSnapshot = running + REPEAT_NANOS;
        snapshots    = 1;
        entry        = new StringBuilder(String.format(Locale.ROOT, "Frame running %.1f ms at %s%n", running / 1.0e6, TIME.format(LocalDateTime.ofInstant(Instant.now(), ZoneId.systemDefault()))));

        stack("main", RenderThreadStack.mainThread());
        stack("render", RenderWorker.thread());
        stack("present", PresentThread.thread());
    }

    private static void snapshot(long running) {
        nextSnapshot += REPEAT_NANOS;
        snapshots ++;

        stack(String.format(Locale.ROOT, "main at %d ms", TimeUnit.NANOSECONDS.toMillis(running)), RenderThreadStack.mainThread());
    }

    private static void finish(long frameNanos) {
        Watched watched = new Watched(watchedStart, frameNanos, entry.append(String.format(Locale.ROOT, "  ended after %.1f ms%n", frameNanos / 1.0e6)).toString());

        entry = null;

        synchronized (CAPTURED) {
            if (CAPTURED.size() < KEEP) {
                CAPTURED.add(watched);
                return;
            }

            Watched shortest = Collections.min(CAPTURED, Comparator.comparingLong(Watched::nanos));

            if (shortest.nanos() < frameNanos)
                CAPTURED.set(CAPTURED.indexOf(shortest), watched);
        }
    }

    private static void stack(String label, Thread thread) {
        StackTraceElement[] frames = thread.getStackTrace();

        entry.append("  ").append(label).append(':');

        for (int index = 0; index < Math.min(DEPTH, frames.length); index ++)
            entry.append(index == 0 ? " " : " < ").append(frames[index].getClassName().substring(frames[index].getClassName().lastIndexOf('.') + 1)).append('.').append(frames[index].getMethodName());

        entry.append(System.lineSeparator());
    }

    private record Watched(long start, long nanos, String text) {
    }
}
