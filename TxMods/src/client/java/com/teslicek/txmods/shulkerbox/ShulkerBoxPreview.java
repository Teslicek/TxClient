package com.teslicek.txmods.shulkerbox;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.mixin.KeyMappingAccessor;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public final class ShulkerBoxPreview {

    private static KeyMapping lockKey;

    private ShulkerBoxPreview() {
    }

    public record TooltipData(List<ItemStack> items) implements TooltipComponent {
    }

    public static void register() {
        lockKey = TxModsClient.key("key.txmods.shulker_lock_tooltip", InputConstants.KEY_LCONTROL);

        ClientTooltipComponentCallback.EVENT.register(data -> {
            if (data instanceof TooltipData component)
                return new ShulkerBoxPreviewClientTooltipComponent(component);

            return null;
        });
    }

    public static boolean isLockKeyPressed() {
        if (lockKey == null)
            return false;

        InputConstants.Key key = ((KeyMappingAccessor) (Object) lockKey).txmods$getBoundKey();

        if (key.getType() != InputConstants.Type.KEYBOARD || key.getValue() == InputConstants.UNKNOWN.getValue())
            return false;

        return InputConstants.isKeyDown(key.getValue());
    }
}
