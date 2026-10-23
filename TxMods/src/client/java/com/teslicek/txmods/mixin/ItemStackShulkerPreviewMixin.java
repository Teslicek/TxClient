package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.shulkerbox.ShulkerBoxPreview;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.TooltipProvider;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemStack.class)
public class ItemStackShulkerPreviewMixin {

    @Inject(method = "getTooltipImage()Ljava/util/Optional;", at = @At("HEAD"), cancellable = true)
    private void txmods$shulkerBoxPreview(CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
        if (!TxModsConfig.enabled(Tweak.CONTAINER_PREVIEW))
            return;

        ItemContainerContents container = txmods$shulkerContainer((ItemStack) (Object) this);

        if (container == null)
            return;

        cir.setReturnValue(ShulkerBoxPreview.tooltipImage(container));
    }

    @Inject(method = "addToTooltip(Lnet/minecraft/core/component/DataComponentType;Lnet/minecraft/world/item/Item$TooltipContext;Lnet/minecraft/world/item/component/TooltipDisplay;Ljava/util/function/Consumer;Lnet/minecraft/world/item/TooltipFlag;)V", at = @At("HEAD"), cancellable = true)
    private <T extends TooltipProvider> void txmods$skipShulkerContainerLines(DataComponentType<T> type, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> consumer, TooltipFlag flag, CallbackInfo ci) {
        if (type != DataComponents.CONTAINER || !TxModsConfig.enabled(Tweak.CONTAINER_PREVIEW))
            return;

        if (txmods$shulkerContainer((ItemStack) (Object) this) != null)
            ci.cancel();
    }

    @Unique
    private static ItemContainerContents txmods$shulkerContainer(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem blockItem))
            return null;

        var block = blockItem.getBlock();

        if (!(block instanceof ShulkerBoxBlock) && !(block instanceof ChestBlock) && !(block instanceof BarrelBlock))
            return null;

        return stack.get(DataComponents.CONTAINER);
    }
}
