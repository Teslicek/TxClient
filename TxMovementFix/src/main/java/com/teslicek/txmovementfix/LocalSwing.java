package com.teslicek.txmovementfix;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;

public final class LocalSwing {

    private static boolean attack = true;

    private LocalSwing() {
    }

    public static void setAttack(boolean attack) {
        LocalSwing.attack = attack;
    }

    public static SwingAnimation animationOf(ItemStack heldItem) {
        return attack ? heldItem.getAttackAnimation() : heldItem.getInteractAnimation();
    }
}
