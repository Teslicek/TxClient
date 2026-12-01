package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.CutoutSlot;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Identifier.class)
public abstract class IdentifierCutoutSlotMixin implements CutoutSlot {

    @Unique
    private @Nullable RenderType txoptimizations$cutout;

    @Override
    public @Nullable RenderType txoptimizations$cutout() {
        return this.txoptimizations$cutout;
    }

    @Override
    public void txoptimizations$setCutout(RenderType type) {
        this.txoptimizations$cutout = type;
    }
}
