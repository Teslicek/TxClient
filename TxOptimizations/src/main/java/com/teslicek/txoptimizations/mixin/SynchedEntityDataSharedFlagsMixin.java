package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.SharedFlags;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.SyncedDataHolder;
import net.minecraft.network.syncher.SynchedEntityData;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SynchedEntityData.class)
public abstract class SynchedEntityDataSharedFlagsMixin {

    @Shadow
    @Final
    private SyncedDataHolder entity;

    @Unique
    private Object[] txoptimizations$values;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$collectValues(SyncedDataHolder entity, SynchedEntityData.DataItem<?>[] itemsById, CallbackInfo ci) {
        this.txoptimizations$values = new Object[itemsById.length];

        for (int id = 0; id < itemsById.length; id ++)
            this.txoptimizations$values[id] = itemsById[id].getValue();
    }

    @SuppressWarnings("unchecked")
    @Overwrite
    public <T> T get(EntityDataAccessor<T> accessor) {
        return (T) this.txoptimizations$values[accessor.id()];
    }

    @Redirect(method = {"set(Lnet/minecraft/network/syncher/EntityDataAccessor;Ljava/lang/Object;Z)V", "assignValue"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/network/syncher/SynchedEntityData$DataItem;setValue(Ljava/lang/Object;)V"))
    private <T> void txoptimizations$storeValue(SynchedEntityData.DataItem<T> dataItem, T value) {
        dataItem.setValue(value);

        this.txoptimizations$values[dataItem.getAccessor().id()] = value;

        if (this.entity instanceof SharedFlags sharedFlags)
            sharedFlags.txoptimizations$storeSyncedValue(dataItem.getAccessor(), value);
    }
}
