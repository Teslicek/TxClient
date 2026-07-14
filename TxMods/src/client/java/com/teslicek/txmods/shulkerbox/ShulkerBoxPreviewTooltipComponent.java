package com.teslicek.txmods.shulkerbox;

import java.util.List;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

public record ShulkerBoxPreviewTooltipComponent(List<ItemStack> items) implements TooltipComponent {
}
