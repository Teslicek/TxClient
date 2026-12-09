package com.teslicek.txoptimizations.gpu;

import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;
import jdk.jfr.Recording;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;

public final class PassiveProfile {

    private static final Logger            LOGGER            = LogUtils.getLogger();
    private static final String            DIRECTORY         = "txoptimizations/passive";
    private static final String            FINISHED          = "[TxOptimizations] Background profiler finished";
    private static final String            PREFIX            = "passive-";
    private static final String            RECORDING         = ".jfr";
    private static final String            SUMMARY           = ".txt";
    private static final String            SAMPLE            = "jdk.ExecutionSample";
    private static final String            NATIVE_SAMPLE     = "jdk.NativeMethodSample";
    private static final String            PARK              = "jdk.ThreadPark";
    private static final String            GC_PAUSE          = "jdk.GCPhasePause";
    private static final String            SAFEPOINT         = "jdk.SafepointBegin";
    private static final Duration          SAMPLE_PERIOD     = Duration.ofMillis(20);
    private static final Duration          LONG_PAUSE        = Duration.ofMillis(1);
    private static final Duration          LONG_PARK         = Duration.ofMillis(10);
    private static final Duration          KEEP_AGE          = Duration.ofMinutes(6);
    private static final long              WINDOW_NANOS      = Duration.ofMinutes(5).toNanos();
    private static final long              BUCKET_NANOS      = 50_000L;
    private static final int               BUCKETS           = 2000;
    private static final int               KEEP_FILES        = 24;
    private static final int               LONGEST_FRAMES    = 5;
    private static final double[]          PERCENTILES       = {0.5, 0.9, 0.99, 0.999};
    private static final String[]          PERCENTILE_LABELS = {"p50", "p90", "p99", "p99.9"};
    private static final DateTimeFormatter FILE_TIME         = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss");
    private static final DateTimeFormatter FRAME_TIME        = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final int[]             HISTOGRAM         = new int[BUCKETS + 1];
    private static final long[]            LONGEST_NANOS     = new long[LONGEST_FRAMES];
    private static final long[]            LONGEST_AT        = new long[LONGEST_FRAMES];
    private static final ExecutorService   WRITER            = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("TxOptimizations Passive Profile").daemon().factory());

    private static Recording recording;
    private static boolean   backgroundProfiles;
    private static boolean   throttledBefore;
    private static long      windowStart;
    private static long      windowNanos;
    private static long      longestNanos;
    private static int       windowFrames;

    private PassiveProfile() {
    }

    public static boolean backgroundProfiles() {
        return backgroundProfiles;
    }

    public static void setBackgroundProfiles(boolean enabled) {
        backgroundProfiles = enabled;
    }

    public static void start() {
        if (recording != null)
            throw new IllegalStateException("The passive profile is already recording");

        BuildInfo.describe();

        Recording started = new Recording();

        started.setName("TxOptimizations passive profile");
        started.enable(SAMPLE).withPeriod(SAMPLE_PERIOD);
        started.enable(NATIVE_SAMPLE).withPeriod(SAMPLE_PERIOD);
        started.enable(PARK).withThreshold(LONG_PARK);
        started.enable(GC_PAUSE).withThreshold(Duration.ZERO);
        started.enable(SAFEPOINT).withThreshold(LONG_PAUSE);
        started.setToDisk(true);
        started.setMaxAge(KEEP_AGE);
        started.start();
        recording = started;
        FrameWatch.start();
    }

    public static void recordFrame(long frameNanos) {
        if (recording == null)
            return;

        long now = System.nanoTime();

        if (windowStart == 0L) {
            windowStart = now;

            return;
        }

        windowFrames ++;
        windowNanos += frameNanos;
        longestNanos = Math.max(longestNanos, frameNanos);

        boolean throttled = Minecraft.getInstance().getFramerateLimitTracker().getThrottleReason() != FramerateLimitTracker.FramerateThrottleReason.NONE;

        if (frameNanos > LONGEST_NANOS[LONGEST_FRAMES - 1] && !throttled && !throttledBefore)
            keepLongest(frameNanos);

        throttledBefore = throttled;
        FrameWatch.frameEnded(now, throttled);

        HISTOGRAM[(int) Math.min(frameNanos / BUCKET_NANOS, BUCKETS)] ++;

        if (now - windowStart < WINDOW_NANOS)
            return;

        Minecraft               minecraft = Minecraft.getInstance();
        LocalDateTime           ended     = LocalDateTime.now();
        FrameWindow             window    = new FrameWindow(windowFrames, (now - windowStart) / 1.0e9, windowNanos, longestNanos, HISTOGRAM.clone(), LONGEST_NANOS.clone(), LONGEST_AT.clone());
        ProfileContext.Snapshot context   = ProfileContext.snapshot(minecraft);
        Path                    directory = minecraft.gameDirectory.toPath().resolve(DIRECTORY);
        Recording               saved     = recording;

        windowStart = now;
        resetWindow();
        WRITER.execute(() -> {
            String name = PREFIX + ended.format(FILE_TIME);

            save(saved, directory, name, summary(name, window, context));
        });

        if (backgroundProfiles && !GpuPassProfiler.isBusy())
            GpuPassProfiler.startBackground();
    }

    static void runInBackground(Runnable job) {
        WRITER.execute(() -> {
            try {
                job.run();
            } catch (RuntimeException exception) {
                LOGGER.error("The background profile failed", exception);
            }
        });
    }

    static void announce() {
        Minecraft minecraft = Minecraft.getInstance();

        minecraft.execute(() -> {
            if (minecraft.level != null)
                minecraft.gui.hud.getChat().addClientSystemMessage(Component.literal(FINISHED));
        });
    }

    private static String summary(String name, FrameWindow window, ProfileContext.Snapshot context) {
        StringBuilder summary = new StringBuilder(String.format(Locale.ROOT, "== %s: %d frames in %.1f s, %.0f fps, mean %.3f ms, max %.3f ms",
            name, window.frames(), window.seconds(), window.frames() / window.seconds(), window.nanos() / 1.0e6 / window.frames(), window.longest() / 1.0e6));

        for (int index = 0; index < PERCENTILES.length; index ++)
            summary.append(String.format(Locale.ROOT, ", %s %.2f ms", PERCENTILE_LABELS[index], percentileMillis(window, PERCENTILES[index])));

        summary.append(System.lineSeparator()).append("Longest unthrottled frames:");

        for (int index = 0; index < LONGEST_FRAMES && window.longestNanos()[index] != 0L; index ++)
            summary.append(String.format(Locale.ROOT, " %.3f ms ending %s", window.longestNanos()[index] / 1.0e6, FRAME_TIME.format(LocalDateTime.ofInstant(Instant.ofEpochMilli(window.longestAt()[index]), ZoneId.systemDefault()))));

        String watched = FrameWatch.take();

        if (!watched.isEmpty())
            summary.append(System.lineSeparator()).append("Threads during frames running past " + FrameWatch.LONG_MILLIS + " ms:").append(System.lineSeparator()).append(watched);

        return summary.append(System.lineSeparator()).append(ProfileContext.format(context)).toString();
    }

    private static void keepLongest(long frameNanos) {
        int slot = LONGEST_FRAMES - 1;

        while (slot > 0 && LONGEST_NANOS[slot - 1] < frameNanos) {
            LONGEST_NANOS[slot] = LONGEST_NANOS[slot - 1];
            LONGEST_AT[slot]    = LONGEST_AT[slot - 1];
            slot --;
        }

        LONGEST_NANOS[slot] = frameNanos;
        LONGEST_AT[slot]    = System.currentTimeMillis();
    }

    private static double percentileMillis(FrameWindow window, double percentile) {
        long target = (long) Math.ceil(window.frames() * percentile);
        long seen   = 0L;

        for (int bucket = 0; bucket < BUCKETS; bucket ++) {
            seen += window.histogram()[bucket];

            if (seen >= target)
                return (bucket + 1) * BUCKET_NANOS / 1.0e6;
        }

        return window.longest() / 1.0e6;
    }

    private static void resetWindow() {
        Arrays.fill(HISTOGRAM, 0);
        Arrays.fill(LONGEST_NANOS, 0L);
        Arrays.fill(LONGEST_AT, 0L);
        windowNanos  = 0L;
        longestNanos = 0L;
        windowFrames = 0;
    }

    private static void save(Recording saved, Path directory, String name, String summary) {
        try {
            Files.createDirectories(directory);
            saved.dump(directory.resolve(name + RECORDING));
            Files.writeString(directory.resolve(name + SUMMARY), summary);
            prune(directory);
        } catch (IOException exception) {
            LOGGER.error("Could not save the passive profile {} to {}", name, directory, exception);
        }
    }

    private record FrameWindow(int frames, double seconds, long nanos, long longest, int[] histogram, long[] longestNanos, long[] longestAt) {
    }

    private static void prune(Path directory) throws IOException {
        List<Path> files;

        try (Stream<Path> listed = Files.list(directory)) {
            files = listed.filter(file -> file.getFileName().toString().startsWith(PREFIX)).sorted().toList();
        }

        List<String> names = files.stream().map(file -> file.getFileName().toString()).map(file -> file.substring(0, file.lastIndexOf('.'))).distinct().toList();

        if (names.size() <= KEEP_FILES)
            return;

        String oldestKept = names.get(names.size() - KEEP_FILES);

        for (Path file : files) {
            if (file.getFileName().toString().compareTo(oldestKept) < 0)
                Files.delete(file);
        }
    }
}
