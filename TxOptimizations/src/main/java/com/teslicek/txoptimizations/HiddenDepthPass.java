package com.teslicek.txoptimizations;

import com.mojang.renderpearl.api.textures.GpuTexture;

public interface HiddenDepthPass {

    void txoptimizations$hideDepth(GpuTexture depth);

    boolean txoptimizations$hidesDepth();
}
