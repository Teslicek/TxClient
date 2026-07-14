package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.BlockEntityTypeCachedRendererAccessor;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(BlockEntityType.class)
public class BlockEntityTypeRendererCacheMixin implements BlockEntityTypeCachedRendererAccessor {

    private @Nullable BlockEntityRenderer<?, ?> txmods$cachedBerInstance;

    @Override
    public @Nullable BlockEntityRenderer<?, ?> txmods$cachedBer() {
        return this.txmods$cachedBerInstance;
    }

    @Override
    public void txmods$assignBer(BlockEntityRenderer<?, ?> renderer) {
        this.txmods$cachedBerInstance = renderer;
    }
}
