package com.teslicek.txoptimizations.gpu;

import com.teslicek.txoptimizations.GpuCubeDraw;
import com.teslicek.txoptimizations.SectionDrawList;
import com.teslicek.txoptimizations.SectionLayers;
import java.util.Arrays;
import java.util.Locale;

public final class ProfileCounters {

    private static long renderPasses;
    private static long pipelineSets;
    private static long pipelineBinds;
    private static long stateOnlyPipelineChanges;
    private static long draws;
    private static long multiDraws;
    private static long indirectDraws;
    private static long batchedDraws;
    private static long cubeSegments;
    private static long splitCubeDraws;
    private static long[] terrainDraws     = new long[0];
    private static long[] terrainTriangles = new long[0];

    private ProfileCounters() {
    }

    static void reset() {
        renderPasses             = 0L;
        pipelineSets             = 0L;
        pipelineBinds            = 0L;
        stateOnlyPipelineChanges = 0L;
        draws                    = 0L;
        multiDraws               = 0L;
        indirectDraws            = 0L;
        batchedDraws             = 0L;
        cubeSegments             = 0L;
        splitCubeDraws           = 0L;
        terrainDraws             = new long[SectionLayers.VALUES.length];
        terrainTriangles         = new long[SectionLayers.VALUES.length];
    }

    public static void countRenderPass() {
        if (GpuPassProfiler.isRecording())
            renderPasses ++;
    }

    public static void countPipelineSet() {
        if (GpuPassProfiler.isRecording())
            pipelineSets ++;
    }

    public static void countPipelineBind() {
        if (GpuPassProfiler.isRecording())
            pipelineBinds ++;
    }

    public static void countStateOnlyPipelineChange() {
        if (GpuPassProfiler.isRecording())
            stateOnlyPipelineChanges ++;
    }

    public static void countDraw() {
        if (GpuPassProfiler.isRecording())
            draws ++;
    }

    public static void countMultiDraw() {
        if (GpuPassProfiler.isRecording())
            multiDraws ++;
    }

    public static void countIndirectDraws(int count) {
        if (GpuPassProfiler.isRecording())
            indirectDraws += count;
    }

    public static void countBatchedDraws(int count) {
        if (GpuPassProfiler.isRecording())
            batchedDraws += count;
    }

    public static void countCubeSegments(GpuCubeDraw draw) {
        if (!GpuPassProfiler.isRecording())
            return;

        int segments = draw.txoptimizations$segments();

        for (int segment = 0; segment < segments; segment ++) {
            int kind = draw.txoptimizations$segmentKind(segment);

            if (kind == GpuCubeDraw.CUBES || kind == GpuCubeDraw.SPLIT)
                cubeSegments ++;
        }

        if (segments > 1)
            splitCubeDraws ++;
    }

    public static void countTerrainDraws(SectionDrawList sectionDraws) {
        if (GpuPassProfiler.isRecording())
            sectionDraws.countDraws(terrainDraws, terrainTriangles);
    }

    static String report(int frames) {
        return String.format(Locale.ROOT, "Per frame: %.1f render passes, %.1f pipeline sets (%.1f differ only in dynamic-able state), %.1f pipeline binds, %.1f draws, %.1f multi-draw calls, %.1f indirect draws, %.1f batched draws, %.1f GPU cube segments, %.1f split cube draws%n", (double) renderPasses / frames, (double) pipelineSets / frames, (double) stateOnlyPipelineChanges / frames, (double) pipelineBinds / frames, (double) draws / frames, (double) multiDraws / frames, (double) indirectDraws / frames, (double) batchedDraws / frames, (double) cubeSegments / frames, (double) splitCubeDraws / frames) + terrainReport(frames);
    }

    private static String terrainReport(int frames) {
        StringBuilder layers = new StringBuilder();

        for (int layer = 0; layer < terrainDraws.length; layer ++)
            layers.append(String.format(Locale.ROOT, ", %s %.0f draws %.3f million", SectionLayers.VALUES[layer].label(), (double) terrainDraws[layer] / frames, terrainTriangles[layer] / 1.0e6 / frames));

        return String.format(Locale.ROOT, "Terrain %.0f draws and %.3f million triangles per frame (%s)%n", (double) Arrays.stream(terrainDraws).sum() / frames, Arrays.stream(terrainTriangles).sum() / 1.0e6 / frames, layers.substring(2));
    }
}
