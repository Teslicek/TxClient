package com.teslicek.txmods.mixin;

import com.teslicek.txmods.renderopt.EntityTypeCachedRendererAccessor;
import com.teslicek.txmods.renderopt.CachedEntityDispatcherAccess;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Entity.class)
public abstract class CachedEntityDispatcherLookupMixin implements CachedEntityDispatcherAccess {

    @SuppressWarnings({"ConstantValue", "RedundantCast"})
    @Override
    public EntityRenderer<?, ?> txmods$dispatcherRendererFromCache() {
        Entity entity = ((Entity)(Object)this);
        EntityType<?> registered = entity.getType();

        EntityTypeCachedRendererAccessor gate = EntityTypeCachedRendererAccessor.class.cast(registered);

        return gate.txmods$cachedEntityRenderer();
    }
}
