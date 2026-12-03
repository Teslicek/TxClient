package com.teslicek.txoptimizations.mixin;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import java.util.List;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntityLookup;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityLookup.class, priority = 999)
public abstract class EntityLookupValuesMixin<T extends EntityAccess> {

    @Shadow
    @Final
    private Int2ObjectMap<T> byId;

    @Unique
    private List<T> txoptimizations$entities;

    @Inject(method = {"add", "remove"}, at = @At("HEAD"))
    private void txoptimizations$dropEntities(T entity, CallbackInfo ci) {
        this.txoptimizations$entities = null;
    }

    @Overwrite
    public Iterable<T> getAllEntities() {
        List<T> entities = this.txoptimizations$entities;

        if (entities == null) {
            entities                      = List.copyOf(this.byId.values());
            this.txoptimizations$entities = entities;
        }

        return entities;
    }
}
