package com.teslicek.txmods;

import com.teslicek.txmods.mixin.ClientInputAccessor;
import com.teslicek.txmods.mixin.LivingEntityJumpDelayAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

public final class NoJumpDelay {

    private static final int DELAY_AFTER_JUMP = 10;

    private static boolean released = false;

    private NoJumpDelay() {
    }

    public static void applyInput(ClientInput input) {
        LocalPlayer player = Minecraft.getInstance().player;
        Input       keys   = input.keyPresses;

        if (player == null || !keys.jump() || !TxModsConfig.enabled(Tweak.NO_JUMP_DELAY) || !canTap(player)) {
            released = false;

            return;
        }

        if (((LivingEntityJumpDelayAccessor) (Object) player).txmods$getNoJumpDelay() == DELAY_AFTER_JUMP)
            released = true;

        if (player.onGround())
            released = false;

        if (released)
            ((ClientInputAccessor) (Object) input).txmods$setKeyPresses(new Input(keys.forward(), keys.backward(), keys.left(), keys.right(), false, keys.shift(), keys.sprint()));
    }

    private static boolean canTap(LocalPlayer player) {
        return !player.getAbilities().mayfly && !player.isPassenger() && !player.onClimbable() && !player.isInLiquid();
    }
}
