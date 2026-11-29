package com.teslicek.txversionspoof.rewrite;

import com.mojang.brigadier.arguments.ArgumentType;
import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import net.minecraft.commands.synchronization.ArgumentTypeInfo;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;

public final class ContentRewriters {

    private static final Identifier LEGACY_COLOR    = Identifier.withDefaultNamespace("color");
    private static final Identifier TEAM_COLOR      = Identifier.withDefaultNamespace("team_color");
    private static final int        NODE_TYPE       = 3;
    private static final int        LITERAL         = 1;
    private static final int        ARGUMENT        = 2;
    private static final int        HAS_REDIRECT    = 8;
    private static final int        HAS_SUGGESTIONS = 16;
    private static final int        HAS_BACKGROUND  = 1;

    private ContentRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:commands", ContentRewriters::commands);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:update_advancements", ContentRewriters::advancements);
    }

    private static void commands(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     nodes  = Wire.varInt(input, output);

        for (int node = 0; node < nodes; node ++) {
            byte flags = input.readByte();

            output.writeByte(flags);

            int children = Wire.varInt(input, output);

            for (int child = 0; child < children; child ++)
                Wire.varInt(input, output);

            if ((flags & HAS_REDIRECT) != 0)
                Wire.varInt(input, output);

            int type = flags & NODE_TYPE;

            if (type == LITERAL)
                Wire.utf(input, output);

            if (type != ARGUMENT)
                continue;

            Wire.utf(input, output);

            ArgumentTypeInfo<?, ?> argument = argument(context, input.readVarInt());

            output.writeVarInt(BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getId(argument));
            copyArgument(argument, input, output);

            if ((flags & HAS_SUGGESTIONS) != 0)
                Wire.utf(input, output);
        }
    }

    private static ArgumentTypeInfo<?, ?> argument(PacketContext context, int legacy) {
        Identifier             legacyName  = context.session().tables().legacyName(Registries.COMMAND_ARGUMENT_TYPE, legacy);
        Identifier             currentName = legacyName.equals(LEGACY_COLOR) ? TEAM_COLOR : legacyName;
        ArgumentTypeInfo<?, ?> argument    = BuiltInRegistries.COMMAND_ARGUMENT_TYPE.getValue(currentName);

        if (argument == null)
            throw new IllegalStateException(LegacyVersion.NAME + " command argument " + legacyName + " has no 26.3 equivalent");

        return argument;
    }

    private static <A extends ArgumentType<?>, T extends ArgumentTypeInfo.Template<A>> void copyArgument(ArgumentTypeInfo<A, T> argument, RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        argument.serializeToNetwork(argument.deserializeFromNetwork(input), output);
    }

    private static void advancements(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        Wire.bool(input, output);

        int added = Wire.varInt(input, output);

        for (int advancement = 0; advancement < added; advancement ++) {
            Wire.utf(input, output);

            if (Wire.bool(input, output))
                Wire.utf(input, output);

            float x = 0.0F;
            float y = 0.0F;

            if (Wire.bool(input, output)) {
                Wire.tag(input, output);
                Wire.tag(input, output);
                ItemStackTemplate.STREAM_CODEC.encode(output, ItemStackTemplate.STREAM_CODEC.decode(input));
                Wire.varInt(input, output);

                int flags = input.readInt();

                output.writeInt(flags);

                if ((flags & HAS_BACKGROUND) != 0)
                    Wire.utf(input, output);

                x = input.readFloat();
                y = input.readFloat();
            }

            int groups = Wire.varInt(input, output);

            for (int group = 0; group < groups; group ++) {
                int criteria = Wire.varInt(input, output);

                for (int criterion = 0; criterion < criteria; criterion ++)
                    Wire.utf(input, output);
            }

            Wire.bool(input, output);
            output.writeFloat(x);
            output.writeFloat(y);
        }
    }
}
