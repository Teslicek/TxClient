package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.IdRemap;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import com.teslicek.txversionspoof.legacy.LegacySounds;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongList;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.clock.ClockNetworkState;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class WorldRewriters {

    private static final int   SECTION_ENTRIES      = 4096;
    private static final int   BIOME_ENTRIES        = 64;
    private static final int   MAX_INDIRECT_BLOCKS  = 8;
    private static final int   MIN_LINEAR_BLOCKS    = 4;
    private static final int   BLOCK_POS_BITS       = 12;
    private static final long  BLOCK_POS_MASK       = (1L << BLOCK_POS_BITS) - 1;
    private static final int   BLOCK_ENTITY_HEADER  = 3;
    private static final int   PARTICLE_FIELDS      = 38;
    private static final int   EXPLOSION_FIELDS     = 32;
    private static final int   BREAK_BLOCK_EVENT    = 2001;
    private static final int   BRUSH_BLOCK_EVENT    = 3008;
    private static final int   DEFAULT_RANDOMIZER   = 0;
    private static final float PAUSED_RATE          = 0.0F;
    private static final float RUNNING_RATE         = 1.0F;

    private static final Map<Integer, EventSound> EVENT_SOUNDS = Map.of(
        1002, new EventSound(SoundEvents.DISPENSER_LAUNCH, SoundSource.BLOCKS, 1.0F, random -> 1.2F),
        1004, new EventSound(SoundEvents.FIREWORK_ROCKET_SHOOT, SoundSource.NEUTRAL, 1.0F, random -> 1.2F),
        1051, new EventSound(SoundEvents.WIND_CHARGE_THROW, SoundSource.BLOCKS, 0.5F, random -> 0.4F / (random.nextFloat() * 0.4F + 0.8F))
    );

    private WorldRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:level_chunk_with_light", WorldRewriters::levelChunk);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:chunks_biomes", WorldRewriters::chunksBiomes);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:forget_level_chunk", WorldRewriters::forgetLevelChunk);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:block_update", WorldRewriters::blockUpdate);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:section_blocks_update", WorldRewriters::sectionBlocksUpdate);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:block_entity_data", WorldRewriters::blockEntityData);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:level_event", WorldRewriters::levelEvent);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:level_particles", WorldRewriters::levelParticles);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:explode", WorldRewriters::explode);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:sound", WorldRewriters::sound);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:sound_entity", WorldRewriters::sound);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:set_time", WorldRewriters::setTime);
    }

    private static void levelChunk(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     x      = input.readInt();
        int                     z      = input.readInt();

        output.writeInt(x);
        output.writeInt(z);

        int heightmaps = Wire.varInt(input, output);

        for (int heightmap = 0; heightmap < heightmaps; heightmap ++) {
            Wire.varInt(input, output);
            Wire.bytes(input, output, Wire.varInt(input, output) * Long.BYTES);
        }

        ByteBuf sections  = input.readSlice(input.readVarInt());
        ByteBuf rewritten = Unpooled.buffer(sections.readableBytes() + sections.readableBytes() / 8);

        try {
            LongList changed = rewriteSections(context, ChunkPos.pack(x, z), new FriendlyByteBuf(sections), new FriendlyByteBuf(rewritten));

            output.writeVarInt(rewritten.readableBytes());
            output.writeBytes(rewritten);

            if (!changed.isEmpty())
                context.sendAfter("minecraft:chunks_biomes", buffer -> writeBiomes(context, buffer, changed));
        } finally {
            rewritten.release();
        }

        blockEntities(context, input, output);
    }

    private static void chunksBiomes(PacketContext context) {
        RegistryFriendlyByteBuf input   = context.input();
        LegacyBiomes            biomes  = context.session().biomes();
        int                     count   = input.readVarInt();
        LongList                chunks  = new LongArrayList(count);
        LongSet                 changed = new LongLinkedOpenHashSet();

        for (int entry = 0; entry < count; entry ++) {
            long            chunk = input.readLong();
            FriendlyByteBuf data  = new FriendlyByteBuf(Unpooled.wrappedBuffer(input.readByteArray()));
            int[]           noise = new int[biomes.sections() * BIOME_ENTRIES];

            for (int section = 0; section < biomes.sections(); section ++)
                biomes.readLegacy(data, noise, section);

            if (data.isReadable())
                throw new IllegalStateException("Biomes of chunk " + ChunkPos.unpack(chunk) + " left " + data.readableBytes() + " bytes unread");

            chunks.add(chunk);
            changed.addAll(biomes.update(chunk, noise));
        }

        changed.removeAll(chunks);
        chunks.addAll(changed);
        writeBiomes(context, context.output(), chunks);
    }

    private static void writeBiomes(PacketContext context, FriendlyByteBuf output, LongList chunks) {
        LegacyBiomes biomes     = context.session().biomes();
        int          globalBits = biomeBits(context);
        ByteBuf      data       = Unpooled.buffer();

        try {
            FriendlyByteBuf sections = new FriendlyByteBuf(data);

            output.writeVarInt(chunks.size());

            for (long chunk : chunks) {
                data.clear();

                for (int section = 0; section < biomes.sections(); section ++)
                    biomes.write(sections, chunk, section, globalBits);

                output.writeLong(chunk);
                output.writeVarInt(data.readableBytes());
                output.writeBytes(data);
            }
        } finally {
            data.release();
        }
    }

    private static int biomeBits(PacketContext context) {
        return Mth.ceillog2(context.session().registries().current().lookupOrThrow(Registries.BIOME).size());
    }

    private static void forgetLevelChunk(PacketContext context) {
        long chunk = context.input().readLong();

        context.session().biomes().forget(chunk);
        context.output().writeLong(chunk);
    }

    private static void blockEntities(PacketContext context, RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        IdRemap types   = context.session().tables().registry(Registries.BLOCK_ENTITY_TYPE);
        int     count   = input.readVarInt();
        ByteBuf entries = Unpooled.buffer();

        try {
            FriendlyByteBuf kept      = new FriendlyByteBuf(entries);
            int             keptCount = 0;

            for (int entity = 0; entity < count; entity ++) {
                ByteBuf               header = input.readSlice(BLOCK_ENTITY_HEADER);
                int                   type   = input.readVarInt();
                Optional<CompoundTag> tag    = ByteBufCodecs.OPTIONAL_COMPOUND_TAG.decode(input);

                if (types.toCurrentOrMissing(type) == IdRemap.MISSING)
                    continue;

                kept.writeBytes(header);
                kept.writeVarInt(type);
                ByteBufCodecs.OPTIONAL_COMPOUND_TAG.encode(kept, tag);
                keptCount ++;
            }

            output.writeVarInt(keptCount);
            output.writeBytes(entries);
        } finally {
            entries.release();
        }
    }

    private static LongList rewriteSections(PacketContext context, long chunk, FriendlyByteBuf input, FriendlyByteBuf output) {
        LegacyBiomes biomes    = context.session().biomes();
        IdRemap      states    = context.session().tables().blockStates();
        int          stateBits = Mth.ceillog2(Block.BLOCK_STATE_REGISTRY.size());
        int          biomeBits = biomeBits(context);
        int[]        noise     = new int[biomes.sections() * BIOME_ENTRIES];
        int[]        ends      = new int[biomes.sections()];
        ByteBuf      blocks    = Unpooled.buffer(input.readableBytes());

        try {
            FriendlyByteBuf blockOutput = new FriendlyByteBuf(blocks);

            for (int section = 0; section < biomes.sections(); section ++) {
                SectionCounts counts      = new SectionCounts();
                int           countsIndex = blocks.writerIndex();

                input.readShort();
                blockOutput.writeShort(0);
                blockOutput.writeShort(0);
                blockStates(input, blockOutput, states, stateBits, counts);
                blockOutput.setShort(countsIndex, counts.blocks);
                blockOutput.setShort(countsIndex + Short.BYTES, counts.fluids);
                ends[section] = blocks.writerIndex();
                biomes.readLegacy(input, noise, section);
            }

            LongList changed = biomes.update(chunk, noise);
            int      start   = 0;

            for (int section = 0; section < biomes.sections(); section ++) {
                output.writeBytes(blocks, start, ends[section] - start);
                start = ends[section];
                biomes.write(output, chunk, section, biomeBits);
            }

            return changed;
        } finally {
            blocks.release();
        }
    }

    private static void blockStates(FriendlyByteBuf input, FriendlyByteBuf output, IdRemap states, int globalBits, SectionCounts counts) {
        int bits = input.readUnsignedByte();

        if (bits == 0) {
            int state = states.toCurrent(input.readVarInt());

            output.writeByte(0);
            output.writeVarInt(state);
            counts.add(state, SECTION_ENTRIES);

            return;
        }

        if (bits <= MAX_INDIRECT_BLOCKS) {
            int   storageBits = Math.max(bits, MIN_LINEAR_BLOCKS);
            int[] palette     = new int[input.readVarInt()];

            output.writeByte(bits);
            output.writeVarInt(palette.length);

            for (int entry = 0; entry < palette.length; entry ++) {
                palette[entry] = states.toCurrent(input.readVarInt());
                output.writeVarInt(palette[entry]);
            }

            long[] data = readLongs(input, storageBits, SECTION_ENTRIES);

            for (int entry = 0; entry < SECTION_ENTRIES; entry ++)
                counts.add(palette[get(data, storageBits, entry)], 1);

            writeLongs(output, data);

            return;
        }

        long[] legacy  = readLongs(input, bits, SECTION_ENTRIES);
        long[] current = new long[longCount(globalBits, SECTION_ENTRIES)];

        for (int entry = 0; entry < SECTION_ENTRIES; entry ++) {
            int state = states.toCurrent(get(legacy, bits, entry));

            set(current, globalBits, entry, state);
            counts.add(state, 1);
        }

        output.writeByte(globalBits);
        writeLongs(output, current);
    }

    static int longCount(int bits, int entries) {
        int perLong = Long.SIZE / bits;

        return (entries + perLong - 1) / perLong;
    }

    static long[] readLongs(FriendlyByteBuf input, int bits, int entries) {
        long[] data = new long[longCount(bits, entries)];

        for (int index = 0; index < data.length; index ++)
            data[index] = input.readLong();

        return data;
    }

    static void writeLongs(FriendlyByteBuf output, long[] data) {
        for (long value : data)
            output.writeLong(value);
    }

    static int get(long[] data, int bits, int entry) {
        int perLong = Long.SIZE / bits;

        return (int) (data[entry / perLong] >>> entry % perLong * bits & (1L << bits) - 1);
    }

    static void set(long[] data, int bits, int entry, int value) {
        int perLong = Long.SIZE / bits;
        int shift   = entry % perLong * bits;

        data[entry / perLong] |= (long) value << shift;
    }

    private static void blockUpdate(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        output.writeLong(input.readLong());
        output.writeVarInt(context.session().tables().blockStates().toCurrent(input.readVarInt()));
    }

    private static void sectionBlocksUpdate(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        IdRemap                 states = context.session().tables().blockStates();

        output.writeLong(input.readLong());

        int count = Wire.varInt(input, output);

        for (int change = 0; change < count; change ++) {
            long packed = input.readVarLong();

            output.writeVarLong((long) states.toCurrent((int) (packed >>> BLOCK_POS_BITS)) << BLOCK_POS_BITS | packed & BLOCK_POS_MASK);
        }
    }

    private static void blockEntityData(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        output.writeLong(input.readLong());

        int type = Wire.varInt(input, output);

        if (context.session().tables().registry(Registries.BLOCK_ENTITY_TYPE).toCurrentOrMissing(type) == IdRemap.MISSING)
            context.cancel();
    }

    private static void levelEvent(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     type   = input.readInt();
        EventSound              sound  = EVENT_SOUNDS.get(type);

        if (sound != null) {
            context.retype("minecraft:sound");
            sound.write(output, BlockPos.of(input.readLong()));
            input.readInt();
            input.readBoolean();
            return;
        }

        output.writeInt(type);
        output.writeLong(input.readLong());

        int data = input.readInt();

        output.writeInt(type == BREAK_BLOCK_EVENT || type == BRUSH_BLOCK_EVENT ? context.session().tables().blockStates().toCurrent(data) : data);
    }

    private static void levelParticles(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        ByteBuf                 fields = input.readSlice(PARTICLE_FIELDS);
        float                   speed  = input.readFloat();
        int                     count  = input.readInt();

        output.writeBytes(input);
        output.writeBytes(fields);
        output.writeFloat(speed);
        output.writeFloat(speed);
        output.writeFloat(speed);
        output.writeVarInt(count);
        output.writeVarInt(DEFAULT_RANDOMIZER);
    }

    private static void explode(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     player = context.session().playerId();

        Wire.bytes(input, output, EXPLOSION_FIELDS);

        Optional<Vec3> knockback = Vec3.STREAM_CODEC.apply(ByteBufCodecs::optional).decode(input);

        ParticleTypes.STREAM_CODEC.apply(ByteBufCodecs::optional).encode(output, Optional.of(ParticleTypes.STREAM_CODEC.decode(input)));
        SoundEvent.STREAM_CODEC.apply(ByteBufCodecs::optional).encode(output, LegacySounds.OPTIONAL.decode(input));
        knockback.ifPresent(impulse -> context.sendAfter("minecraft:add_entity_motion", motion -> {
            motion.writeVarInt(player);
            Vec3.LP_STREAM_CODEC.encode(motion, impulse);
        }));
    }

    private static void sound(PacketContext context) {
        int sound = context.input().readVarInt();

        if (LegacySounds.isEmpty(sound)) {
            context.cancel();
            return;
        }

        context.output().writeVarInt(sound);
    }

    private static void setTime(PacketContext context) {
        RegistryFriendlyByteBuf input    = context.input();
        RegistryFriendlyByteBuf output   = context.output();
        Registry<WorldClock>    clocks   = context.session().registries().current().lookupOrThrow(Registries.WORLD_CLOCK);
        long                    gameTime = input.readLong();
        long                    dayTime  = input.readLong();
        ClockNetworkState       state    = new ClockNetworkState(dayTime, 0.0F, input.readBoolean() ? RUNNING_RATE : PAUSED_RATE);

        output.writeLong(gameTime);
        output.writeVarInt(2);
        clock(output, clocks, WorldClocks.OVERWORLD, state);
        clock(output, clocks, WorldClocks.THE_END, state);
    }

    private static void clock(RegistryFriendlyByteBuf output, Registry<WorldClock> clocks, ResourceKey<WorldClock> key, ClockNetworkState state) {
        Holder<WorldClock> clock = clocks.getOrThrow(key);

        WorldClock.STREAM_CODEC.encode(output, clock);
        ClockNetworkState.STREAM_CODEC.encode(output, state);
    }

    private record EventSound(Holder<SoundEvent> sound, SoundSource source, float volume, ToDoubleFunction<RandomSource> pitch) {

        private static final double POSITION_SCALE = 8.0;

        private void write(RegistryFriendlyByteBuf output, BlockPos pos) {
            RandomSource random = RandomSource.create();
            Vec3         center = Vec3.atCenterOf(pos);

            SoundEvent.STREAM_CODEC.encode(output, this.sound);
            output.writeEnum(this.source);
            output.writeInt((int) (center.x * POSITION_SCALE));
            output.writeInt((int) (center.y * POSITION_SCALE));
            output.writeInt((int) (center.z * POSITION_SCALE));
            output.writeFloat(this.volume);
            output.writeFloat((float) this.pitch.applyAsDouble(random));
            output.writeLong(random.nextLong());
        }
    }

    private static final class SectionCounts {

        private static final boolean[] NON_AIR = flags(state -> !state.isAir());
        private static final boolean[] FLUID   = flags(state -> !state.isAir() && !state.getFluidState().isEmpty());

        private int blocks;
        private int fluids;

        private void add(int state, int count) {
            if (NON_AIR[state])
                this.blocks += count;

            if (FLUID[state])
                this.fluids += count;
        }

        private static boolean[] flags(Predicate<BlockState> test) {
            boolean[] flags = new boolean[Block.BLOCK_STATE_REGISTRY.size()];

            for (BlockState state : Block.BLOCK_STATE_REGISTRY)
                flags[Block.getId(state)] = test.test(state);

            return flags;
        }
    }
}
