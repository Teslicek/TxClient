package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.CutoutSlot;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(RenderTypes.class)
public abstract class RenderTypesCutoutSlotMixin {

    @Shadow
    public static RenderType entityCutout(Identifier texture, boolean affectsOutline) {
        throw new AssertionError();
    }

    @Overwrite
    public static RenderType entityCutout(Identifier texture) {
        CutoutSlot slot = (CutoutSlot) (Object) texture;
        RenderType type = slot.txoptimizations$cutout();

        if (type != null)
            return type;

        type = entityCutout(texture, true);
        slot.txoptimizations$setCutout(type);

        return type;
    }
}
