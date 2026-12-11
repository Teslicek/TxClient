package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import com.teslicek.txversionspoof.LegacyTables;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class LegacyBlockStateCodec implements StreamCodec<RegistryFriendlyByteBuf, BlockState> {

    public static final LegacyBlockStateCodec INSTANCE = new LegacyBlockStateCodec();

    private LegacyBlockStateCodec() {
    }

    @Override
    public BlockState decode(RegistryFriendlyByteBuf input) {
        int id = VarInt.read(input);

        return Block.BLOCK_STATE_REGISTRY.byIdOrThrow(LegacyRegistryAccess.isLegacy(input) ? LegacyTables.get().blockStates().toCurrent(id) : id);
    }

    @Override
    public void encode(RegistryFriendlyByteBuf output, BlockState state) {
        int id = Block.getId(state);

        VarInt.write(output, LegacyRegistryAccess.isLegacy(output) ? LegacyTables.get().blockStates().toLegacy(id) : id);
    }
}
