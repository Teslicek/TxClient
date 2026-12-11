package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import com.teslicek.txversionspoof.LegacyTables;
import com.teslicek.txversionspoof.LegacyVersion;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.particles.BubbleColumnUpParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.WaterCurrentDownParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;

public final class LegacyParticles {

    private static final Identifier                      CURRENT_DOWN     = Identifier.withDefaultNamespace("current_down");
    private static final Identifier                      BUBBLE_COLUMN_UP = Identifier.withDefaultNamespace("bubble_column_up");
    private static final Identifier                      ITEM_SNOWBALL    = Identifier.withDefaultNamespace("item_snowball");
    private static final WaterCurrentDownParticleOptions LEGACY_CURRENT   = new WaterCurrentDownParticleOptions(0.6F);
    private static final BubbleColumnUpParticleOptions   LEGACY_BUBBLE    = new BubbleColumnUpParticleOptions(0.0F);

    private LegacyParticles() {
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ParticleOptions> wrap(StreamCodec<RegistryFriendlyByteBuf, ParticleOptions> current) {
        return new StreamCodec<>() {
            @Override
            public ParticleOptions decode(RegistryFriendlyByteBuf input) {
                if (!LegacyRegistryAccess.isLegacy(input))
                    return current.decode(input);

                int        start = input.readerIndex();
                Identifier name  = LegacyTables.get().legacyName(Registries.PARTICLE_TYPE, VarInt.read(input));

                if (name.equals(CURRENT_DOWN))
                    return LEGACY_CURRENT;

                if (name.equals(BUBBLE_COLUMN_UP))
                    return LEGACY_BUBBLE;

                if (name.equals(ITEM_SNOWBALL))
                    return new ItemParticleOption(ParticleTypes.ITEM, Items.SNOWBALL);

                input.readerIndex(start);

                return current.decode(input);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf output, ParticleOptions options) {
                if (!LegacyRegistryAccess.isLegacy(output)) {
                    current.encode(output, options);
                    return;
                }

                if (options.equals(LEGACY_CURRENT)) {
                    VarInt.write(output, LegacyTables.get().legacyId(Registries.PARTICLE_TYPE, CURRENT_DOWN));
                    return;
                }

                if (options.equals(LEGACY_BUBBLE)) {
                    VarInt.write(output, LegacyTables.get().legacyId(Registries.PARTICLE_TYPE, BUBBLE_COLUMN_UP));
                    return;
                }

                if (options instanceof WaterCurrentDownParticleOptions || options instanceof BubbleColumnUpParticleOptions)
                    throw new EncoderException(LegacyVersion.NAME + " has no particle " + options);

                current.encode(output, options);
            }
        };
    }
}
