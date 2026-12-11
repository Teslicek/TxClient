package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyTables;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class LegacySounds {

    public static final StreamCodec<RegistryFriendlyByteBuf, Optional<Holder<SoundEvent>>> OPTIONAL = StreamCodec.of(LegacySounds::write, LegacySounds::read);

    private static final Identifier EMPTY = Identifier.withDefaultNamespace("intentionally_empty");

    private LegacySounds() {
    }

    public static boolean isEmpty(int holderId) {
        return holderId == emptyHolderId();
    }

    private static Optional<Holder<SoundEvent>> read(RegistryFriendlyByteBuf input) {
        int start = input.readerIndex();

        if (isEmpty(VarInt.read(input)))
            return Optional.empty();

        input.readerIndex(start);

        return Optional.of(SoundEvent.STREAM_CODEC.decode(input));
    }

    private static void write(RegistryFriendlyByteBuf output, Optional<Holder<SoundEvent>> sound) {
        if (sound.isEmpty()) {
            VarInt.write(output, emptyHolderId());
            return;
        }

        SoundEvent.STREAM_CODEC.encode(output, sound.get());
    }

    private static int emptyHolderId() {
        return LegacyTables.get().legacyId(Registries.SOUND_EVENT, EMPTY) + 1;
    }
}
