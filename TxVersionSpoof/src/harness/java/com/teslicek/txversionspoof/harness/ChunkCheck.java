package com.teslicek.txversionspoof.harness;

import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerFactory;

final class ChunkCheck {

    private static final int SIZE = 16;

    private final PalettedContainerFactory factory;
    private final Map<String, Integer>     blocks = new TreeMap<>();
    private int                            chunks;
    private int                            bedrockChunks;

    ChunkCheck(RegistryAccess registries) {
        this.factory = PalettedContainerFactory.create(registries);
    }

    synchronized void check(ClientboundLevelChunkWithLightPacket packet) {
        FriendlyByteBuf buffer  = packet.chunkData().getReadBuffer();
        boolean         bedrock = false;
        int             section = 0;

        while (buffer.isReadable()) {
            int   start      = buffer.readerIndex();
            short nonEmpty   = buffer.readShort();
            short fluids     = buffer.readShort();

            buffer.readerIndex(start);

            LevelChunkSection read = new LevelChunkSection(this.factory);

            read.read(buffer);

            int countedBlocks = 0;
            int countedFluids = 0;

            for (int y = 0; y < SIZE; y ++) {
                for (int z = 0; z < SIZE; z ++) {
                    for (int x = 0; x < SIZE; x ++) {
                        BlockState state = read.getBlockState(x, y, z);

                        if (!state.isAir())
                            countedBlocks ++;

                        if (!state.getFluidState().isEmpty())
                            countedFluids ++;

                        if (section == 0 && y == 0 && state.is(Blocks.BEDROCK))
                            bedrock = true;

                        this.blocks.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
                    }
                }
            }

            if (countedBlocks != nonEmpty || countedFluids != fluids)
                throw new IllegalStateException("Chunk " + packet.x() + "," + packet.z() + " section " + section + " sent " + nonEmpty + " blocks and " + fluids + " fluids but holds " + countedBlocks + " and " + countedFluids);

            section ++;
        }

        this.chunks ++;

        if (bedrock)
            this.bedrockChunks ++;
    }

    synchronized void print() {
        System.out.println("[harness] chunks " + this.chunks + ", with bedrock floor " + this.bedrockChunks);
        this.blocks.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(25).forEach(entry -> System.out.println("[harness] block " + entry.getKey() + " " + entry.getValue()));
    }
}
