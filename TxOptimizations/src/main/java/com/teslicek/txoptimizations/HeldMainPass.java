package com.teslicek.txoptimizations;

import com.mojang.renderpearl.api.textures.GpuTextureView;
import org.jspecify.annotations.Nullable;

public interface HeldMainPass {

    @Nullable GpuTextureView txoptimizations$heldDepthFor(GpuTextureView color);
}
