package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.LpVec3;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public final class ServerboundRewriters {

    private static final int INTERACT                 = 0;
    private static final int ATTACK                   = 1;
    private static final int INTERACT_AT              = 2;
    private static final int MAIN_HAND                = 0;
    private static final int NO_SPECTATE_TARGET       = 0;
    private static final int REQUEST_GAMERULE_VALUES  = 2;
    private static final int CHANGE_DESTROY_DIRECTION = 1;
    private static final int CANCEL_USE_ITEM          = 7;
    private static final int SHIFT                    = 1 << 5;
    private static final int SIGN_LINES               = 4;
    private static final int SIGN_LINE_LENGTH         = 384;
    private static final int FRONT_TEXT               = 1;
    private static final int NO_MOVE_FLAGS            = 0;

    private ServerboundRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:accept_teleportation", ServerboundRewriters::acceptTeleportation);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:attack", ServerboundRewriters::attack);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:interact", ServerboundRewriters::interact);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:punch", ServerboundRewriters::punch);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:spectator_action", ServerboundRewriters::spectatorAction);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:set_game_rule", PacketContext::cancel);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:client_command", ServerboundRewriters::clientCommand);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:player_action", ServerboundRewriters::playerAction);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:player_input", ServerboundRewriters::playerInput);
        rewriters.serverbound(ConnectionProtocol.PLAY, "minecraft:sign_update", ServerboundRewriters::signUpdate);
    }

    private static void acceptTeleportation(PacketContext context) {
        RegistryFriendlyByteBuf input = context.input();

        context.output().writeVarInt(input.readVarInt());

        double x    = input.readDouble();
        double y    = input.readDouble();
        double z    = input.readDouble();
        float  yRot = input.readFloat();
        float  xRot = input.readFloat();

        context.sendAfter("minecraft:move_player_pos_rot", output -> {
            output.writeDouble(x);
            output.writeDouble(y);
            output.writeDouble(z);
            output.writeFloat(yRot);
            output.writeFloat(xRot);
            output.writeByte(NO_MOVE_FLAGS);
        });
    }

    private static void attack(PacketContext context) {
        RegistryFriendlyByteBuf output = context.output();

        context.retype("minecraft:interact");
        output.writeVarInt(context.input().readVarInt());
        output.writeVarInt(ATTACK);
        output.writeBoolean(context.session().sneaking());
    }

    private static void interact(PacketContext context) {
        RegistryFriendlyByteBuf input     = context.input();
        RegistryFriendlyByteBuf output    = context.output();
        int                     entity    = input.readVarInt();
        int                     hand      = input.readVarInt();
        Vec3                    location  = LpVec3.read(input);
        boolean                 secondary = input.readBoolean();

        context.session().setSneaking(secondary);
        context.sendBefore("minecraft:interact", before -> {
            before.writeVarInt(entity);
            before.writeVarInt(INTERACT_AT);
            before.writeFloat((float) location.x);
            before.writeFloat((float) location.y);
            before.writeFloat((float) location.z);
            before.writeVarInt(hand);
            before.writeBoolean(secondary);
        });
        output.writeVarInt(entity);
        output.writeVarInt(INTERACT);
        output.writeVarInt(hand);
        output.writeBoolean(secondary);
    }

    private static void punch(PacketContext context) {
        context.retype("minecraft:swing");
        context.output().writeVarInt(MAIN_HAND);
    }

    private static void spectatorAction(PacketContext context) {
        int target = context.input().readVarInt();

        if (target == NO_SPECTATE_TARGET) {
            context.cancel();
            return;
        }

        RegistryFriendlyByteBuf output = context.output();

        context.retype("minecraft:interact");
        output.writeVarInt(target - 1);
        output.writeVarInt(ATTACK);
        output.writeBoolean(context.session().sneaking());
    }

    private static void clientCommand(PacketContext context) {
        int action = context.input().readVarInt();

        if (action == REQUEST_GAMERULE_VALUES) {
            context.cancel();
            return;
        }

        context.output().writeVarInt(action);
    }

    private static void playerAction(PacketContext context) {
        int action = context.input().readVarInt();

        if (action == CHANGE_DESTROY_DIRECTION || action == CANCEL_USE_ITEM) {
            context.cancel();
            return;
        }

        int legacy = action > CHANGE_DESTROY_DIRECTION ? action - 1 : action;

        context.output().writeVarInt(action > CANCEL_USE_ITEM ? legacy - 1 : legacy);
    }

    private static void playerInput(PacketContext context) {
        byte flags = context.input().readByte();

        context.session().setSneaking((flags & SHIFT) != 0);
        context.output().writeByte(flags);
    }

    private static void signUpdate(PacketContext context) {
        RegistryFriendlyByteBuf input  = context.input();
        RegistryFriendlyByteBuf output = context.output();
        long                    pos    = input.readLong();
        String[]                lines  = new String[SIGN_LINES];

        for (int line = 0; line < SIGN_LINES; line ++)
            lines[line] = input.readUtf(SIGN_LINE_LENGTH);

        output.writeLong(pos);
        output.writeBoolean(input.readVarInt() == FRONT_TEXT);

        for (String line : lines)
            output.writeUtf(line);
    }
}
