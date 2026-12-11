package com.teslicek.txversionspoof.rewrite;

import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongList;
import java.util.Arrays;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.LinearCongruentialGenerator;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import org.jspecify.annotations.Nullable;

public final class LegacyBiomes {

    private static final int     QUART_BITS          = 2;
    private static final int     QUART_MASK          = 3;
    private static final int     QUARTS              = 4;
    private static final int     NOISE_ENTRIES       = 64;
    private static final int     BLOCK_BITS          = 4;
    private static final int     BLOCKS              = 16;
    private static final int     BLOCK_ENTRIES       = 4096;
    private static final int     WINDOW              = 6;
    private static final int     CORNERS             = 8;
    private static final int     AXES                = 3;
    private static final int     ABSENT              = -1;
    private static final int     MAX_LEGACY_INDIRECT = 3;
    private static final int     MAX_INDIRECT        = 8;
    private static final int     FIDDLE_SHIFT        = 24;
    private static final int     FIDDLE_RANGE        = 1024;
    private static final double  FIDDLE_SCALE        = 0.9;
    private static final int[][] NEIGHBORS           = { { -1, -1 }, { -1, 0 }, { -1, 1 }, { 0, -1 }, { 0, 1 }, { 1, -1 }, { 1, 0 }, { 1, 1 } };

    private final Long2ObjectMap<int[]> columns = new Long2ObjectOpenHashMap<>();
    private @Nullable String            dimension;
    private long                        seed;
    private int                         minQuartY;
    private int                         sections;

    void enter(String dimension, long seed, int minY, int height) {
        if (!dimension.equals(this.dimension))
            this.columns.clear();

        this.dimension = dimension;
        this.seed      = seed;
        this.minQuartY = minY >> QUART_BITS;
        this.sections  = height / BLOCKS;
    }

    void reset() {
        this.columns.clear();
        this.dimension = null;
    }

    int sections() {
        return this.sections;
    }

    void forget(long chunk) {
        this.columns.remove(chunk);
    }

    LongList update(long chunk, int[] noise) {
        int[]    previous = this.columns.get(chunk);
        LongList changed  = new LongArrayList();
        int      x        = ChunkPos.getX(chunk);
        int      z        = ChunkPos.getZ(chunk);

        for (int[] offset : NEIGHBORS) {
            long neighbor = ChunkPos.pack(x - offset[0], z - offset[1]);

            if (!this.columns.containsKey(neighbor) || !this.edgeChanged(this.columns.get(neighbor), previous, noise, offset[0], offset[1]))
                continue;

            int[] before = this.band(neighbor, offset[0], offset[1]);

            this.columns.put(chunk, noise);

            int[] after = this.band(neighbor, offset[0], offset[1]);

            this.restore(chunk, previous);

            if (!Arrays.equals(before, after))
                changed.add(neighbor);
        }

        this.columns.put(chunk, noise);

        return changed;
    }

    void readLegacy(FriendlyByteBuf input, int[] noise, int section) {
        int bits   = input.readUnsignedByte();
        int offset = section * NOISE_ENTRIES;

        if (bits == 0) {
            Arrays.fill(noise, offset, offset + NOISE_ENTRIES, input.readVarInt());
            return;
        }

        int[] palette = bits <= MAX_LEGACY_INDIRECT ? new int[input.readVarInt()] : null;

        if (palette != null) {
            for (int entry = 0; entry < palette.length; entry ++)
                palette[entry] = input.readVarInt();
        }

        long[] data = WorldRewriters.readLongs(input, bits, NOISE_ENTRIES);

        for (int entry = 0; entry < NOISE_ENTRIES; entry ++) {
            int value = WorldRewriters.get(data, bits, entry);

            noise[offset + entry] = palette == null ? value : palette[value];
        }
    }

    void write(FriendlyByteBuf output, long chunk, int section, int globalBits) {
        int[] window = this.window(chunk, section);

        if (uniform(window)) {
            output.writeByte(0);
            output.writeVarInt(window[0]);
            return;
        }

        double[] fiddles = this.fiddles(chunk, section);
        int[]    blocks  = new int[BLOCK_ENTRIES];

        for (int y = 0; y < BLOCKS; y ++) {
            for (int z = 0; z < BLOCKS; z ++) {
                for (int x = 0; x < BLOCKS; x ++)
                    blocks[(y << BLOCK_BITS | z) << BLOCK_BITS | x] = zoomBlock(window, fiddles, x, y, z);
            }
        }

        writeContainer(output, blocks, globalBits);
    }

    private int[] band(long chunk, int offsetX, int offsetZ) {
        IntArrayList biomes = new IntArrayList();
        int          minX   = offsetX > 0 ? BLOCKS - 2 : 0;
        int          maxX   = offsetX < 0 ? 1 : BLOCKS - 1;
        int          minZ   = offsetZ > 0 ? BLOCKS - 2 : 0;
        int          maxZ   = offsetZ < 0 ? 1 : BLOCKS - 1;

        for (int section = 0; section < this.sections; section ++) {
            int[]    window  = this.window(chunk, section);
            double[] fiddles = uniform(window) ? null : this.fiddles(chunk, section);

            for (int y = 0; y < BLOCKS; y ++) {
                for (int z = minZ; z <= maxZ; z ++) {
                    for (int x = minX; x <= maxX; x ++)
                        biomes.add(fiddles == null ? window[0] : zoomBlock(window, fiddles, x, y, z));
                }
            }
        }

        return biomes.toIntArray();
    }

    private void restore(long chunk, int[] previous) {
        if (previous == null)
            this.columns.remove(chunk);
        else
            this.columns.put(chunk, previous);
    }

    private int[] window(long chunk, int section) {
        int[] column = this.columns.get(chunk);

        if (column == null)
            throw new IllegalStateException("No " + this.dimension + " biomes for chunk " + ChunkPos.unpack(chunk));

        int   chunkX = ChunkPos.getX(chunk);
        int   chunkZ = ChunkPos.getZ(chunk);
        int   baseX  = (chunkX << QUART_BITS) - 1;
        int   baseY  = this.minQuartY + section * QUARTS - 1;
        int   baseZ  = (chunkZ << QUART_BITS) - 1;
        int[] window = new int[WINDOW * WINDOW * WINDOW];

        for (int x = 0; x < WINDOW; x ++) {
            for (int y = 0; y < WINDOW; y ++) {
                for (int z = 0; z < WINDOW; z ++)
                    window[windowIndex(x, y, z)] = this.noise(column, chunkX, chunkZ, baseX + x, baseY + y, baseZ + z);
            }
        }

        return window;
    }

    private double[] fiddles(long chunk, int section) {
        int      baseX   = (ChunkPos.getX(chunk) << QUART_BITS) - 1;
        int      baseY   = this.minQuartY + section * QUARTS - 1;
        int      baseZ   = (ChunkPos.getZ(chunk) << QUART_BITS) - 1;
        double[] fiddles = new double[WINDOW * WINDOW * WINDOW * AXES];

        for (int x = 0; x < WINDOW; x ++) {
            for (int y = 0; y < WINDOW; y ++) {
                for (int z = 0; z < WINDOW; z ++)
                    this.fiddle(fiddles, windowIndex(x, y, z) * AXES, baseX + x, baseY + y, baseZ + z);
            }
        }

        return fiddles;
    }

    private static boolean uniform(int[] window) {
        for (int biome : window) {
            if (biome != window[0])
                return false;
        }

        return true;
    }

    private static int zoomBlock(int[] window, double[] fiddles, int x, int y, int z) {
        int    absX    = x + QUARTS - 2;
        int    absY    = y + QUARTS - 2;
        int    absZ    = z + QUARTS - 2;
        int    parentX = absX >> QUART_BITS;
        int    parentY = absY >> QUART_BITS;
        int    parentZ = absZ >> QUART_BITS;
        double fractX  = (absX & QUART_MASK) / 4.0;
        double fractY  = (absY & QUART_MASK) / 4.0;
        double fractZ  = (absZ & QUART_MASK) / 4.0;
        int    nearest = 0;
        double minimum = Double.POSITIVE_INFINITY;

        for (int corner = 0; corner < CORNERS; corner ++) {
            boolean evenX     = (corner & 4) == 0;
            boolean evenY     = (corner & 2) == 0;
            boolean evenZ     = (corner & 1) == 0;
            int     index     = windowIndex(evenX ? parentX : parentX + 1, evenY ? parentY : parentY + 1, evenZ ? parentZ : parentZ + 1) * AXES;
            double  distanceX = evenX ? fractX : fractX - 1.0;
            double  distanceY = evenY ? fractY : fractY - 1.0;
            double  distanceZ = evenZ ? fractZ : fractZ - 1.0;
            double  distance  = Mth.square(distanceZ + fiddles[index + 2]) + Mth.square(distanceY + fiddles[index + 1]) + Mth.square(distanceX + fiddles[index]);

            if (minimum > distance) {
                nearest = corner;
                minimum = distance;
            }
        }

        return window[windowIndex((nearest & 4) == 0 ? parentX : parentX + 1, (nearest & 2) == 0 ? parentY : parentY + 1, (nearest & 1) == 0 ? parentZ : parentZ + 1)];
    }

    private void fiddle(double[] fiddles, int index, int quartX, int quartY, int quartZ) {
        long value = LinearCongruentialGenerator.next(this.seed, quartX);

        value = LinearCongruentialGenerator.next(value, quartY);
        value = LinearCongruentialGenerator.next(value, quartZ);
        value = LinearCongruentialGenerator.next(value, quartX);
        value = LinearCongruentialGenerator.next(value, quartY);
        value = LinearCongruentialGenerator.next(value, quartZ);

        for (int axis = 0; axis < AXES; axis ++) {
            fiddles[index + axis] = fiddle(value);
            value                 = LinearCongruentialGenerator.next(value, this.seed);
        }
    }

    private int noise(int[] column, int chunkX, int chunkZ, int quartX, int quartY, int quartZ) {
        int   localY = Math.clamp(quartY - this.minQuartY, 0, this.sections * QUARTS - 1);
        int[] source = this.columns.get(ChunkPos.pack(quartX >> QUART_BITS, quartZ >> QUART_BITS));

        if (source == null) {
            source = column;
            quartX = Math.clamp(quartX, chunkX << QUART_BITS, (chunkX << QUART_BITS) + QUART_MASK);
            quartZ = Math.clamp(quartZ, chunkZ << QUART_BITS, (chunkZ << QUART_BITS) + QUART_MASK);
        }

        return source[noiseIndex(quartX & QUART_MASK, localY, quartZ & QUART_MASK)];
    }

    private boolean edgeChanged(int[] neighbor, int[] previous, int[] current, int offsetX, int offsetZ) {
        for (int localY = 0; localY < this.sections * QUARTS; localY ++) {
            for (int x = 0; x < QUARTS; x ++) {
                if (offsetX != 0 && x != (offsetX > 0 ? 0 : QUART_MASK))
                    continue;

                for (int z = 0; z < QUARTS; z ++) {
                    if (offsetZ != 0 && z != (offsetZ > 0 ? 0 : QUART_MASK))
                        continue;

                    int before = previous == null ? neighbor[noiseIndex(offsetX == 0 ? x : QUART_MASK - x, localY, offsetZ == 0 ? z : QUART_MASK - z)] : previous[noiseIndex(x, localY, z)];

                    if (before != current[noiseIndex(x, localY, z)])
                        return true;
                }
            }
        }

        return false;
    }

    private static void writeContainer(FriendlyByteBuf output, int[] blocks, int globalBits) {
        Int2IntOpenHashMap indices = new Int2IntOpenHashMap();
        IntArrayList       palette = new IntArrayList();

        indices.defaultReturnValue(ABSENT);

        for (int biome : blocks) {
            if (indices.putIfAbsent(biome, palette.size()) == ABSENT)
                palette.add(biome);
        }

        if (palette.size() == 1) {
            output.writeByte(0);
            output.writeVarInt(palette.getInt(0));
            return;
        }

        int bits = Mth.ceillog2(palette.size());

        if (bits > MAX_INDIRECT) {
            long[] data = new long[WorldRewriters.longCount(globalBits, BLOCK_ENTRIES)];

            for (int entry = 0; entry < BLOCK_ENTRIES; entry ++)
                WorldRewriters.set(data, globalBits, entry, blocks[entry]);

            output.writeByte(globalBits);
            WorldRewriters.writeLongs(output, data);
            return;
        }

        long[] data = new long[WorldRewriters.longCount(bits, BLOCK_ENTRIES)];

        for (int entry = 0; entry < BLOCK_ENTRIES; entry ++)
            WorldRewriters.set(data, bits, entry, indices.get(blocks[entry]));

        output.writeByte(bits);
        output.writeVarInt(palette.size());
        palette.forEach(output::writeVarInt);
        WorldRewriters.writeLongs(output, data);
    }

    private static int windowIndex(int x, int y, int z) {
        return (x * WINDOW + z) * WINDOW + y;
    }

    private static int noiseIndex(int x, int y, int z) {
        return (y << QUART_BITS | z) << QUART_BITS | x;
    }

    private static double fiddle(long value) {
        return (Math.floorMod(value >> FIDDLE_SHIFT, FIDDLE_RANGE) / (double) FIDDLE_RANGE - 0.5) * FIDDLE_SCALE;
    }
}
