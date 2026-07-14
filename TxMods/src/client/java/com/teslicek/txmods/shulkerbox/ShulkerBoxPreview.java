package com.teslicek.txmods.shulkerbox;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxModsKeyBindings;
import com.teslicek.txmods.mixin.KeyMappingAccessor;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public class ShulkerBoxPreview implements ClientModInitializer {

    private static KeyMapping lockKey;

    @Override
    public void onInitializeClient() {
        lockKey = new KeyMapping("key.txmods.shulker_lock_tooltip", GLFW.GLFW_KEY_LEFT_CONTROL, TxModsKeyBindings.CATEGORY);
        KeyMappingHelper.registerKeyMapping(lockKey);

        ClientTooltipComponentCallback.EVENT.register(data -> {
            if (data instanceof ShulkerBoxPreviewTooltipComponent component)
                return new ShulkerBoxPreviewClientTooltipComponent(component);

            return null;
        });
    }

    public static boolean isLockKeyPressed() {
        if (lockKey == null)
            return false;

        InputConstants.Key key = ((KeyMappingAccessor) (Object) lockKey).txmods$getBoundKey();

        if (key.getType() != InputConstants.Type.KEYSYM || key.getValue() == InputConstants.UNKNOWN.getValue())
            return false;

        long handle = Minecraft.getInstance().getWindow().handle();

        return GLFW.glfwGetKey(handle, key.getValue()) == GLFW.GLFW_PRESS;
    }
}
