package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.teslicek.txmods.FramerateLimit;
import net.minecraft.client.gui.components.debugchart.FpsDebugChart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FpsDebugChart.class)
public abstract class FpsDebugChartFramerateMixin {

    @ModifyExpressionValue(method = "extractAdditionalLinesAndLabels", at = @At(value = "CONSTANT", args = "intValue=250"), require = 1)
    private int txmods$highestFramerateLine(int highest) {
        return FramerateLimit.MAX;
    }
}
