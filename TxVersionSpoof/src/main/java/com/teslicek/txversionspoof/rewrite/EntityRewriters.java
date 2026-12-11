package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.IdRemap;
import com.teslicek.txversionspoof.LegacyTables;
import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import com.teslicek.txversionspoof.SpoofSession;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.LpVec3;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.scores.TeamColor;

public final class EntityRewriters {

    private static final int        DATA_END            = 0xFF;
    private static final int        LINEAR_PATH         = 0;
    private static final int        NO_PREVIOUS_MODE    = -1;
    private static final int        TEAM_CREATE         = 0;
    private static final int        TEAM_CHANGE         = 2;
    private static final int        SWING_MAIN_HAND     = 0;
    private static final int        SWING_OFF_HAND      = 3;
    private static final int        LEGACY_WAKE_UP      = 2;
    private static final int        LEGACY_CRITICAL_HIT = 4;
    private static final int        LEGACY_MAGIC_HIT    = 5;
    private static final int        WAKE_UP             = 0;
    private static final int        CRITICAL_HIT        = 1;
    private static final int        MAGIC_CRITICAL_HIT  = 2;
    private static final int        MAIN_HAND           = 0;
    private static final int        OFF_HAND            = 1;
    private static final int        LEGACY_FORMATTINGS  = 22;
    private static final int        UUID_BYTES          = 16;
    private static final int        POSITION_BYTES      = 24;
    private static final int        ROTATION_BYTES      = 2;
    private static final Identifier PLAYER              = Identifier.withDefaultNamespace("player");
    private static final Identifier FALLING_BLOCK       = Identifier.withDefaultNamespace("falling_block");

    private EntityRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:login", EntityRewriters::login);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:respawn", EntityRewriters::respawn);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:move_entity_pos", context -> moveEntity(context, true, false));
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:move_entity_pos_rot", context -> moveEntity(context, true, true));
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:move_entity_rot", EntityRewriters::rotateEntity);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:entity_position_sync", EntityRewriters::positionSync);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:rotate_head", EntityRewriters::rotateHead);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:add_entity", EntityRewriters::addEntity);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:remove_entities", EntityRewriters::removeEntities);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:set_entity_data", EntityRewriters::entityData);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:animate", EntityRewriters::animate);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:set_player_team", EntityRewriters::playerTeam);
    }

    private static void login(PacketContext context) {
        RegistryFriendlyByteBuf input    = context.input();
        RegistryFriendlyByteBuf output   = context.output();
        SpoofSession            session  = context.session();
        int                     playerId = input.readInt();

        output.writeInt(playerId);
        session.setPlayerId(playerId);
        session.clearEntities();
        session.biomes().reset();
        session.trackEntity(playerId, session.tables().legacyId(Registries.ENTITY_TYPE, PLAYER));
        Wire.bool(input, output);

        int levels = Wire.varInt(input, output);

        for (int level = 0; level < levels; level ++)
            Wire.utf(input, output);

        Wire.varInt(input, output);
        Wire.varInt(input, output);
        Wire.varInt(input, output);
        Wire.bool(input, output);
        Wire.bool(input, output);
        Wire.bool(input, output);
        spawnInfo(session, input, output);
        output.writeBoolean(session.encrypted());
    }

    private static void respawn(PacketContext context) {
        SpoofSession session  = context.session();
        int          playerId = session.playerId();

        session.clearEntities();
        session.trackEntity(playerId, session.tables().legacyId(Registries.ENTITY_TYPE, PLAYER));
        spawnInfo(session, context.input(), context.output());
    }

    private static void spawnInfo(SpoofSession session, RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        DimensionType dimensionType = session.registries().current().lookupOrThrow(Registries.DIMENSION_TYPE).byIdOrThrow(Wire.varInt(input, output));
        String        dimension     = input.readUtf();

        session.biomes().enter(dimension, input.readLong(), dimensionType.minY(), dimensionType.height());
        output.writeUtf(dimension);
        output.writeVarInt(input.readByte());

        byte previous = input.readByte();

        output.writeVarInt(previous == NO_PREVIOUS_MODE ? 0 : previous + 1);
        input.readBoolean();
        Wire.bool(input, output);

        if (Wire.bool(input, output)) {
            Wire.utf(input, output);
            output.writeLong(input.readLong());
        }

        Wire.varInt(input, output);
        Wire.varInt(input, output);
    }

    private static void moveEntity(PacketContext context, boolean position, boolean rotation) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        Wire.varInt(input, output);

        short xa = input.readShort();
        short ya = input.readShort();
        short za = input.readShort();
        byte  yRot = rotation ? input.readByte() : 0;
        byte  xRot = rotation ? input.readByte() : 0;

        output.writeVarInt(input.readBoolean() ? 1 : 0);

        if (position) {
            output.writeShort(xa);
            output.writeShort(ya);
            output.writeShort(za);
        }

        if (rotation) {
            output.writeByte(yRot);
            output.writeByte(xRot);
        }
    }

    private static void rotateEntity(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        Wire.varInt(input, output);

        byte yRot = input.readByte();
        byte xRot = input.readByte();

        Wire.bool(input, output);
        output.writeByte(yRot);
        output.writeByte(xRot);
    }

    private static void positionSync(PacketContext context) {
        RegistryFriendlyByteBuf input   = context.input();
        RegistryFriendlyByteBuf output  = context.output();
        SpoofSession            session = context.session();
        int                     id      = Wire.varInt(input, output);

        if (id != session.playerId() && !session.hasHeadRotation(id)) {
            context.cancel();
            return;
        }

        output.writeVarInt(LINEAR_PATH);
        Wire.bytes(input, output, POSITION_BYTES);
        input.skipBytes(POSITION_BYTES);

        float yRot = input.readFloat();

        output.writeFloat(yRot);
        output.writeFloat(input.readFloat());
        output.writeFloat(id == session.playerId() ? yRot : Mth.unpackDegrees(session.headRotation(id)));
    }

    private static void rotateHead(PacketContext context) {
        RegistryFriendlyByteBuf input    = context.input();
        RegistryFriendlyByteBuf output   = context.output();
        int                     id       = Wire.varInt(input, output);
        byte                    rotation = input.readByte();

        context.session().rotateHead(id, rotation);
        output.writeByte(rotation);
    }

    private static void addEntity(PacketContext context) {
        RegistryFriendlyByteBuf input   = context.input();
        RegistryFriendlyByteBuf output  = context.output();
        SpoofSession            session = context.session();
        int                     id      = Wire.varInt(input, output);

        Wire.bytes(input, output, UUID_BYTES);

        int type = Wire.varInt(input, output);

        Wire.bytes(input, output, POSITION_BYTES);
        LpVec3.write(output, LpVec3.read(input));
        Wire.bytes(input, output, ROTATION_BYTES);

        byte headRotation = input.readByte();

        output.writeByte(headRotation);
        session.trackEntity(id, type, headRotation);

        int data = input.readVarInt();

        output.writeVarInt(type == session.tables().legacyId(Registries.ENTITY_TYPE, FALLING_BLOCK) ? session.tables().blockStates().toCurrent(data) : data);
    }

    private static void removeEntities(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     count  = Wire.varInt(input, output);

        for (int entity = 0; entity < count; entity ++)
            context.session().untrackEntity(Wire.varInt(input, output));
    }

    private static void entityData(PacketContext context) {
        RegistryFriendlyByteBuf input   = context.input();
        RegistryFriendlyByteBuf output  = context.output();
        SpoofSession            session = context.session();
        LegacyTables            tables  = session.tables();
        int                     type    = session.entityType(Wire.varInt(input, output));
        int[]                   indices = type == IdRemap.MISSING ? null : tables.entityDataIndices(type);

        while (true) {
            int index = input.readUnsignedByte();

            if (index == DATA_END) {
                output.writeByte(DATA_END);
                return;
            }

            EntityDataSerializer<?> serializer = tables.serializer(input.readVarInt());
            int                     current    = currentIndex(indices, index, type, tables);

            if (current == IdRemap.MISSING)
                throw new IllegalStateException("Entity data index " + index + " of " + tables.legacyName(Registries.ENTITY_TYPE, type) + " has no 26.4 equivalent");

            output.writeByte(current);
            output.writeVarInt(EntityDataSerializers.getSerializedId(serializer));
            copyValue(serializer, tables, input, output);
        }
    }

    private static int currentIndex(int[] indices, int index, int type, LegacyTables tables) {
        if (indices == null)
            return index;

        if (index >= indices.length)
            throw new IllegalStateException(LegacyVersion.NAME + " " + tables.legacyName(Registries.ENTITY_TYPE, type) + " has no entity data index " + index);

        return indices[index];
    }

    private static <T> void copyValue(EntityDataSerializer<T> serializer, LegacyTables tables, RegistryFriendlyByteBuf input, RegistryFriendlyByteBuf output) {
        if (serializer == EntityDataSerializers.BLOCK_STATE) {
            output.writeVarInt(tables.blockStates().toCurrent(input.readVarInt()));
            return;
        }

        if (serializer == EntityDataSerializers.OPTIONAL_BLOCK_STATE) {
            int state = input.readVarInt();

            output.writeVarInt(state == 0 ? 0 : tables.blockStates().toCurrent(state));
            return;
        }

        serializer.codec().encode(output, serializer.codec().decode(input));
    }

    private static void animate(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        int                     id     = input.readVarInt();
        int                     action = input.readUnsignedByte();

        switch (action) {
            case SWING_MAIN_HAND, SWING_OFF_HAND -> {
                context.retype("minecraft:swing_animation");
                output.writeVarInt(id);
                output.writeVarInt(action == SWING_MAIN_HAND ? MAIN_HAND : OFF_HAND);
                SwingAnimation.STREAM_CODEC.encode(output, SwingAnimation.DEFAULT);
            }
            case LEGACY_WAKE_UP -> animation(output, id, WAKE_UP);
            case LEGACY_CRITICAL_HIT -> animation(output, id, CRITICAL_HIT);
            case LEGACY_MAGIC_HIT -> animation(output, id, MAGIC_CRITICAL_HIT);
            default -> context.cancel();
        }
    }

    private static void animation(RegistryFriendlyByteBuf output, int id, int action) {
        output.writeVarInt(id);
        output.writeByte(action);
    }

    private static void playerTeam(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();

        Wire.utf(input, output);

        byte method = input.readByte();

        output.writeByte(method);

        if (method != TEAM_CREATE && method != TEAM_CHANGE)
            return;

        Wire.tag(input, output);

        byte options    = input.readByte();
        int  visibility = input.readVarInt();
        int  collision  = input.readVarInt();
        int  color      = input.readVarInt();

        Wire.tag(input, output);
        Wire.tag(input, output);
        output.writeVarInt(visibility);
        output.writeVarInt(collision);

        if (color < 0 || color >= LEGACY_FORMATTINGS)
            throw new IllegalStateException("Team color " + color + " is not a chat formatting");

        boolean colored = color < TeamColor.values().length;

        output.writeBoolean(colored);

        if (colored)
            TeamColor.STREAM_CODEC.encode(output, TeamColor.values()[color]);

        output.writeByte(options);
    }
}
