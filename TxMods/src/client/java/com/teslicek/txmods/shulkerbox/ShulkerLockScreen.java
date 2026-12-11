package com.teslicek.txmods.shulkerbox;

import net.minecraft.world.inventory.Slot;
import org.jspecify.annotations.Nullable;

public interface ShulkerLockScreen {

    @Nullable Slot txmods$lockedSlot();

    int txmods$lockedX();

    int txmods$lockedY();
}
