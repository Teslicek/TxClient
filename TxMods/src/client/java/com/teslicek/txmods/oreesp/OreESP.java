package com.teslicek.txmods.oreesp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.teslicek.txmods.TxModsKeyBindings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

public class OreESP implements ClientModInitializer {

    private static final int CHUNK_RADIUS = 4;
    private static final int Y_RADIUS     = 32;
    private static final int HIDDEN_MASKS = (1 << 0) | (1 << 3) | (1 << 5) | (1 << 10) | (1 << 12) | (1 << 15);

    private static final Map<Block, Integer>   ORE_COLORS    = buildColorMap();
    private static final Predicate<BlockState> ORE_PREDICATE = state -> ORE_COLORS.containsKey(state.getBlock());

    private static KeyMapping          toggleKey;
    private static volatile List<Edge> cache = List.of();
    private static boolean             wasDown;

    public record Edge(Vec3 from, Vec3 to, AABB bounds, int argb) {}

    private record GroupKey(int axis, int transA, int transB) {}

    @Override
    public void onInitializeClient() {
        toggleKey = new KeyMapping("key.txmods.ore_esp", GLFW.GLFW_KEY_X, TxModsKeyBindings.CATEGORY);
        KeyMappingHelper.registerKeyMapping(toggleKey);
        ClientTickEvents.END_CLIENT_TICK.register(OreESP::onEndClientTick);
    }

    public static boolean isHeld() {
        return toggleKey != null && toggleKey.isDown();
    }

    public static List<Edge> getCache() {
        return cache;
    }

    public static void onSessionEnd() {
        cache   = List.of();
        wasDown = false;
    }

    private static void onEndClientTick(Minecraft client) {
        if (toggleKey == null)
            return;

        boolean isDown = toggleKey.isDown();

        if (isDown == wasDown)
            return;

        wasDown = isDown;

        if (!isDown) {
            cache = List.of();
            return;
        }

        ClientLevel level = client.level;
        Player player = client.player;

        if (level == null || player == null)
            return;

        cache = scanAndOutline(level, player.blockPosition());
    }

    private static List<Edge> scanAndOutline(ClientLevel level, BlockPos center) {
        Map<Integer, Set<Long>> byColor = scanByColor(level, center);
        List<Edge> result = new ArrayList<>();

        for (Map.Entry<Integer, Set<Long>> entry : byColor.entrySet())
            outlineSurface(entry.getValue(), entry.getKey(), result);

        return List.copyOf(result);
    }

    private static Map<Integer, Set<Long>> scanByColor(ClientLevel level, BlockPos center) {
        Map<Integer, Set<Long>> byColor = new HashMap<>();

        int centerChunkX = center.getX() >> 4;
        int centerChunkZ = center.getZ() >> 4;
        int minY = Math.max(level.getMinY(), center.getY() - Y_RADIUS);
        int maxY = Math.min(level.getMaxY(), center.getY() + Y_RADIUS);
        int minSectionY = level.getMinSectionY();
        int minSecIdx = (minY >> 4) - minSectionY;
        int maxSecIdx = (maxY >> 4) - minSectionY;

        for (int dx = -CHUNK_RADIUS; dx <= CHUNK_RADIUS; dx++) {
            for (int dz = -CHUNK_RADIUS; dz <= CHUNK_RADIUS; dz++) {
                int chunkX = centerChunkX + dx;
                int chunkZ = centerChunkZ + dz;

                if (!level.hasChunk(chunkX, chunkZ))
                    continue;

                LevelChunk chunk = level.getChunk(chunkX, chunkZ);
                LevelChunkSection[] sections = chunk.getSections();
                int baseX = chunkX << 4;
                int baseZ = chunkZ << 4;

                for (int si = minSecIdx; si <= maxSecIdx; si++) {
                    LevelChunkSection section = sections[si];

                    if (section.hasOnlyAir())
                        continue;

                    if (!section.maybeHas(ORE_PREDICATE))
                        continue;

                    int sectionBaseY = (si + minSectionY) << 4;
                    int yLo = Math.max(0, minY - sectionBaseY);
                    int yHi = Math.min(15, maxY - sectionBaseY);

                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            for (int y = yLo; y <= yHi; y++) {
                                BlockState state = section.getBlockState(x, y, z);
                                Integer color = ORE_COLORS.get(state.getBlock());

                                if (color == null)
                                    continue;

                                byColor.computeIfAbsent(color, k -> new HashSet<>())
                                    .add(BlockPos.asLong(baseX + x, sectionBaseY + y, baseZ + z));
                            }
                        }
                    }
                }
            }
        }

        return byColor;
    }

    private static void outlineSurface(Set<Long> positions, int color, List<Edge> out) {
        Map<GroupKey, List<Integer>> groups = new HashMap<>();

        for (long packed : positions) {
            int cx = BlockPos.getX(packed);
            int cy = BlockPos.getY(packed);
            int cz = BlockPos.getZ(packed);

            for (int a = 0; a <= 1; a++) {
                for (int b = 0; b <= 1; b++) {
                    bucketEdge(positions, groups, 0, cx,     cy + a, cz + b);
                    bucketEdge(positions, groups, 1, cx + a, cy,     cz + b);
                    bucketEdge(positions, groups, 2, cx + a, cy + b, cz);
                }
            }
        }

        emitRuns(groups, color, out);
    }

    private static void bucketEdge(Set<Long> positions, Map<GroupKey, List<Integer>> groups, int axis, int x, int y, int z) {
        if (isHiddenEdge(positions, axis, x, y, z))
            return;

        GroupKey key;
        int parallel;

        switch (axis) {
            case 0 -> { key = new GroupKey(0, y, z); parallel = x; }
            case 1 -> { key = new GroupKey(1, x, z); parallel = y; }
            case 2 -> { key = new GroupKey(2, x, y); parallel = z; }
            default -> throw new IllegalStateException("axis: " + axis);
        }

        groups.computeIfAbsent(key, k -> new ArrayList<>()).add(parallel);
    }

    private static void emitRuns(Map<GroupKey, List<Integer>> groups, int color, List<Edge> out) {
        for (Map.Entry<GroupKey, List<Integer>> entry : groups.entrySet()) {
            GroupKey key = entry.getKey();
            List<Integer> coords = entry.getValue();
            coords.sort(null);

            int runStart = coords.get(0);
            int runEnd = runStart;

            for (int i = 1; i < coords.size(); i++) {
                int c = coords.get(i);

                if (c == runEnd)
                    continue;

                if (c == runEnd + 1) {
                    runEnd = c;
                    continue;
                }

                emitRun(out, key, runStart, runEnd, color);
                runStart = c;
                runEnd = c;
            }

            emitRun(out, key, runStart, runEnd, color);
        }
    }

    private static void emitRun(List<Edge> out, GroupKey key, int start, int end, int color) {
        int a = key.transA();
        int b = key.transB();
        double fx, fy, fz, tx, ty, tz;

        switch (key.axis()) {
            case 0 -> { fx = start; fy = a;     fz = b;     tx = end + 1; ty = a;       tz = b; }
            case 1 -> { fx = a;     fy = start; fz = b;     tx = a;       ty = end + 1; tz = b; }
            case 2 -> { fx = a;     fy = b;     fz = start; tx = a;       ty = b;       tz = end + 1; }
            default -> throw new IllegalStateException("axis: " + key.axis());
        }

        out.add(new Edge(new Vec3(fx, fy, fz), new Vec3(tx, ty, tz), new AABB(fx, fy, fz, tx, ty, tz), color));
    }

    private static boolean isHiddenEdge(Set<Long> positions, int axis, int x, int y, int z) {
        long c00, c01, c10, c11;

        switch (axis) {
            case 0 -> {
                c00 = BlockPos.asLong(x, y - 1, z - 1);
                c01 = BlockPos.asLong(x, y - 1, z);
                c10 = BlockPos.asLong(x, y,     z - 1);
                c11 = BlockPos.asLong(x, y,     z);
            }
            case 1 -> {
                c00 = BlockPos.asLong(x - 1, y, z - 1);
                c01 = BlockPos.asLong(x - 1, y, z);
                c10 = BlockPos.asLong(x,     y, z - 1);
                c11 = BlockPos.asLong(x,     y, z);
            }
            case 2 -> {
                c00 = BlockPos.asLong(x - 1, y - 1, z);
                c01 = BlockPos.asLong(x - 1, y,     z);
                c10 = BlockPos.asLong(x,     y - 1, z);
                c11 = BlockPos.asLong(x,     y,     z);
            }
            default -> throw new IllegalStateException("axis: " + axis);
        }

        int mask = (positions.contains(c00) ? 1 : 0)
                 | (positions.contains(c01) ? 2 : 0)
                 | (positions.contains(c10) ? 4 : 0)
                 | (positions.contains(c11) ? 8 : 0);

        return ((HIDDEN_MASKS >> mask) & 1) != 0;
    }

    private static Map<Block, Integer> buildColorMap() {
        Map<Block, Integer> map = new IdentityHashMap<>();

        int diamond  = 0xFF4DD0E1;
        int emerald  = 0xFF2ECC71;
        int gold     = 0xFFFFD700;
        int iron     = 0xFFEEEEEE;
        int copper   = 0xFFD17B40;
        int redstone = 0xFFE53935;
        int lapis    = 0xFF1565C0;
        int coal     = 0xFF424242;
        int debris   = 0xFFB71C1C;
        int quartz   = 0xFFFFFFFF;

        map.put(Blocks.DIAMOND_ORE,             diamond);
        map.put(Blocks.DEEPSLATE_DIAMOND_ORE,   diamond);
        map.put(Blocks.EMERALD_ORE,             emerald);
        map.put(Blocks.DEEPSLATE_EMERALD_ORE,   emerald);
        map.put(Blocks.GOLD_ORE,                gold);
        map.put(Blocks.DEEPSLATE_GOLD_ORE,      gold);
        map.put(Blocks.NETHER_GOLD_ORE,         gold);
        map.put(Blocks.IRON_ORE,                iron);
        map.put(Blocks.DEEPSLATE_IRON_ORE,      iron);
        map.put(Blocks.COPPER_ORE,              copper);
        map.put(Blocks.DEEPSLATE_COPPER_ORE,    copper);
        map.put(Blocks.REDSTONE_ORE,            redstone);
        map.put(Blocks.DEEPSLATE_REDSTONE_ORE,  redstone);
        map.put(Blocks.LAPIS_ORE,               lapis);
        map.put(Blocks.DEEPSLATE_LAPIS_ORE,     lapis);
        map.put(Blocks.COAL_ORE,                coal);
        map.put(Blocks.DEEPSLATE_COAL_ORE,      coal);
        map.put(Blocks.ANCIENT_DEBRIS,          debris);
        map.put(Blocks.NETHER_QUARTZ_ORE,       quartz);

        map.put(Blocks.DIAMOND_BLOCK,           diamond);
        map.put(Blocks.EMERALD_BLOCK,           emerald);
        map.put(Blocks.GOLD_BLOCK,              gold);
        map.put(Blocks.RAW_GOLD_BLOCK,          gold);
        map.put(Blocks.IRON_BLOCK,              iron);
        map.put(Blocks.RAW_IRON_BLOCK,          iron);
        map.put(Blocks.COPPER_BLOCK.weathering().unaffected(), copper);
        map.put(Blocks.RAW_COPPER_BLOCK,        copper);
        map.put(Blocks.REDSTONE_BLOCK,          redstone);
        map.put(Blocks.LAPIS_BLOCK,             lapis);
        map.put(Blocks.COAL_BLOCK,              coal);
        map.put(Blocks.NETHERITE_BLOCK,         debris);
        map.put(Blocks.QUARTZ_BLOCK,            quartz);

        return map;
    }
}
