package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.BlockEntityTypeCachedRendererAccessor;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockEntityRenderDispatcher.class, priority = 900)
public abstract class BlockEntityRenderDispatcherCacheMixin {

    @Shadow
    @Final
    private Map<BlockEntityType<?>, BlockEntityRenderer<?, ?>> renderers;

    @Overwrite
    @SuppressWarnings("unchecked")
    public @Nullable <E extends BlockEntity, S extends BlockEntityRenderState> BlockEntityRenderer<E, S> getRenderer(
            E blockEntity) {

        BlockEntityTypeCachedRendererAccessor gate =
                BlockEntityTypeCachedRendererAccessor.class.cast(blockEntity.getType());

        return (BlockEntityRenderer<E, S>) gate.txmods$cachedBer();
    }

    @Inject(method = "onResourceManagerReload", at = @At("RETURN"))
    private void txmods$populateBlockEntityRendererCache(ResourceManager manager, CallbackInfo ci) {

        for (Entry<BlockEntityType<?>, BlockEntityRenderer<?, ?>> entry : this.renderers.entrySet())
            BlockEntityTypeCachedRendererAccessor.class.cast(entry.getKey()).txmods$assignBer(entry.getValue());
    }
}
