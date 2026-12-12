package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanGpuTexture;
import com.teslicek.txoptimizations.HeldClear;
import org.joml.Vector4fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VulkanGpuTexture.class)
public abstract class VulkanGpuTextureHeldClearMixin implements HeldClear {

    @Unique
    private @Nullable Vector4fc txoptimizations$heldClear;

    @Override
    public @Nullable Vector4fc txoptimizations$heldClear() {
        return this.txoptimizations$heldClear;
    }

    @Override
    public void txoptimizations$setHeldClear(@Nullable Vector4fc color) {
        this.txoptimizations$heldClear = color;
    }
}
