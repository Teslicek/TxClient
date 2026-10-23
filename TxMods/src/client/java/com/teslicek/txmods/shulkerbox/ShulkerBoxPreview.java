package com.teslicek.txmods.shulkerbox;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.mixin.KeyMappingAccessor;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.client.rendering.v1.ClientTooltipComponentCallback;
import net.minecraft.client.KeyMapping;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

public final class ShulkerBoxPreview {

    private static KeyMapping    lockKey;
    private static CachedTooltip cachedTooltip;

    private ShulkerBoxPreview() {
    }

    public record TooltipData(List<ItemStack> items) implements TooltipComponent {
    }

    private record CachedTooltip(ItemContainerContents contents, Optional<TooltipComponent> image) {
    }

    public static void register() {
        lockKey = TxModsClient.key("key.txmods.shulker_lock_tooltip", InputConstants.KEY_LCONTROL);

        ClientTooltipComponentCallback.EVENT.register(data -> {
            if (data instanceof TooltipData component)
                return new ShulkerBoxPreviewClientTooltipComponent(component);

            return null;
        });
    }

    public static Optional<TooltipComponent> tooltipImage(ItemContainerContents contents) {
        CachedTooltip cached = cachedTooltip;

        if (cached != null && cached.contents() == contents)
            return cached.image();

        NonNullList<ItemStack> inv = NonNullList.withSize(27, ItemStack.EMPTY);

        contents.copyInto(inv);

        Optional<TooltipComponent> image = Optional.of(new TooltipData(inv));

        cachedTooltip = new CachedTooltip(contents, image);

        return image;
    }

    public static boolean isLockKeyPressed() {
        if (!TxModsConfig.enabled(Tweak.CONTAINER_PREVIEW))
            return false;

        InputConstants.Key key = ((KeyMappingAccessor) (Object) lockKey).txmods$getBoundKey();

        if (key.getType() != InputConstants.Type.KEYBOARD || key.getValue() == InputConstants.UNKNOWN.getValue())
            return false;

        return InputConstants.isKeyDown(key.getValue());
    }
}
