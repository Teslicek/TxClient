package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.LegacyTables;
import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

public final class ContentRewriters {

    private static final Map<String, String> RENAMED_ARGUMENTS = Map.of(
        "brigadier:bool", "minecraft:bool",
        "minecraft:color", "minecraft:team_color",
        "minecraft:resource_key", "minecraft:resource",
        "minecraft:resource_or_tag_key", "minecraft:resource_or_tag"
    );
    private static final List<String>        STRING_ARGUMENTS  = List.of("minecraft:word", "minecraft:quoted_string", "minecraft:greedy_string");
    private static final Identifier          ASK_SERVER        = Identifier.withDefaultNamespace("ask_server");
    private static final Set<Identifier>     SUGGESTIONS       = Set.of(ASK_SERVER, Identifier.withDefaultNamespace("available_sounds"), Identifier.withDefaultNamespace("summonable_entities"));
    private static final int                 NODE_TYPE         = 3;
    private static final int                 LITERAL           = 1;
    private static final int                 ARGUMENT          = 2;
    private static final int                 HAS_REDIRECT      = 8;
    private static final int                 HAS_SUGGESTIONS   = 16;
    private static final int                 HAS_BACKGROUND    = 1;
    private static final int                 HAS_MIN           = 1;
    private static final int                 HAS_MAX           = 2;
    private static final int                 MULTIPLE_HOLDERS  = 1;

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
            argument(context.session().tables(), input, output);

            if ((flags & HAS_SUGGESTIONS) != 0)
                suggestion(input, output);
        }
    }

    private static void argument(LegacyTables tables, RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        String legacy = tables.legacyName(Registries.COMMAND_ARGUMENT_TYPE, input.readVarInt()).toString();

        switch (legacy) {
            case "brigadier:float" -> bounds(input, output, "minecraft:float", Float.BYTES);
            case "brigadier:double" -> bounds(input, output, "minecraft:double", Double.BYTES);
            case "brigadier:integer" -> bounds(input, output, "minecraft:integer", Integer.BYTES);
            case "brigadier:long" -> bounds(input, output, "minecraft:long", Long.BYTES);
            case "brigadier:string" -> type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, STRING_ARGUMENTS.get(input.readVarInt()));
            case "minecraft:entity" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, legacy);
                output.writeByte(input.readByte());
            }
            case "minecraft:score_holder" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, legacy);
                output.writeBoolean((input.readByte() & MULTIPLE_HOLDERS) != 0);
            }
            case "minecraft:time" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, legacy);
                output.writeByte(HAS_MIN);
                output.writeInt(input.readInt());
            }
            case "minecraft:vec2", "minecraft:vec3" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, legacy);
                output.writeBoolean(true);
            }
            case "minecraft:resource", "minecraft:resource_key", "minecraft:resource_or_tag", "minecraft:resource_or_tag_key", "minecraft:resource_selector" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, RENAMED_ARGUMENTS.getOrDefault(legacy, legacy));
                Identifier.STREAM_CODEC.encode(output, Identifier.STREAM_CODEC.decode(input));
            }
            case "minecraft:loot_table", "minecraft:loot_predicate", "minecraft:loot_modifier" -> {
                type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, legacy);
                output.writeVarInt(BuiltInRegistries.CONTEXT_KEY_SET.getIdOrThrow(LootContextParamSets.ALL_PARAMS));
            }
            default -> type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, RENAMED_ARGUMENTS.getOrDefault(legacy, legacy));
        }
    }

    private static void bounds(RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output, String type, int size) {
        byte flags = input.readByte();

        if ((flags & ~(HAS_MIN | HAS_MAX)) != 0)
            throw new IllegalStateException(LegacyVersion.NAME + " number argument has unknown flags " + flags);

        type(output, BuiltInRegistries.COMMAND_ARGUMENT_TYPE, type);
        output.writeByte(flags);
        Wire.bytes(input, output, Integer.bitCount(flags) * size);
    }

    private static void suggestion(RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        Identifier legacy = Identifier.STREAM_CODEC.decode(input);

        type(output, BuiltInRegistries.COMMAND_SUGGESTION_TYPE, (SUGGESTIONS.contains(legacy) ? legacy : ASK_SERVER).toString());
    }

    private static <T> void type(RegistryFriendlyByteBuf output, Registry<T> registry, String name) {
        T type = registry.getValue(Identifier.parse(name));

        if (type == null)
            throw new IllegalStateException(LegacyVersion.NAME + " " + registry.key().identifier() + " entry " + name + " has no 26.4 equivalent");

        output.writeVarInt(registry.getIdOrThrow(type));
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
