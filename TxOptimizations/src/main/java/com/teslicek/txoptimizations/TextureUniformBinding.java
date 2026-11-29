package com.teslicek.txoptimizations;

import com.mojang.renderpearl.util.TextureViewAndSampler;
import org.jspecify.annotations.Nullable;

public interface TextureUniformBinding {

    void txoptimizations$setTexture(int id, TextureViewAndSampler binding);

    void txoptimizations$setUniform(int id, @Nullable Object value);
}
