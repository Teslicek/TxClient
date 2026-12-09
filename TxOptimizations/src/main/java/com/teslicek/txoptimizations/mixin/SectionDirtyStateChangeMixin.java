package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ClientClock;
import com.teslicek.txoptimizations.SectionChanges;
import com.teslicek.txoptimizations.SectionSubset;
import net.minecraft.client.SectionUpdateTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SectionUpdateTracker.SectionDirtyState.class, priority = 999)
public abstract class SectionDirtyStateChangeMixin implements SectionChanges {

    @Shadow
    private boolean isDirty;

    @Shadow
    private boolean isDirtyFromPlayer;

    @Shadow
    private long sectionNode;

    @Unique
    private int txoptimizations$changes;

    @Overwrite
    public void setDirty(boolean fromPlayer) {
        boolean wasDirty = this.isDirty;

        ClientClock.worldChanged();
        this.txoptimizations$changes ++;

        if (!wasDirty)
            SectionSubset.DIRTY.beginChange();

        this.isDirty           = true;
        this.isDirtyFromPlayer = fromPlayer | (wasDirty && this.isDirtyFromPlayer);

        if (!wasDirty)
            SectionSubset.DIRTY.endChange();
    }

    @Inject(method = "setSectionNode", at = @At("HEAD"), require = 1)
    private void txoptimizations$changeReusedSlot(long sectionNode, CallbackInfo ci) {
        if (sectionNode != this.sectionNode)
            this.txoptimizations$changes ++;
    }

    @Override
    public int txoptimizations$changes() {
        return this.txoptimizations$changes;
    }

    @Override
    public void txoptimizations$change() {
        this.txoptimizations$changes ++;
    }
}
