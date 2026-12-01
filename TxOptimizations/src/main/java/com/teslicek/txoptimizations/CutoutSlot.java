package com.teslicek.txoptimizations;

import net.minecraft.client.renderer.rendertype.RenderType;
import org.jspecify.annotations.Nullable;

public interface CutoutSlot {

    @Nullable RenderType txoptimizations$cutout();

    void txoptimizations$setCutout(RenderType type);
}
