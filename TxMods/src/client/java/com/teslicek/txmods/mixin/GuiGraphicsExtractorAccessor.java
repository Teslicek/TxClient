package com.teslicek.txmods.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GuiGraphicsExtractor.class)
public interface GuiGraphicsExtractorAccessor {

    @Accessor("mouseX")
    int txmods$getMouseX();

    @Accessor("mouseY")
    int txmods$getMouseY();

    @Accessor("deferredTooltip")
    @Nullable
    Runnable txmods$getDeferredTooltip();

    @Accessor("deferredTooltip")
    void txmods$setDeferredTooltip(@Nullable Runnable deferredTooltip);

    @Accessor("guiRenderState")
    GuiRenderState txmods$getGuiRenderState();
}
