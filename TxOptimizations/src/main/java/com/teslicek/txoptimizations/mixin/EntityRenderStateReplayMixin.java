package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ReplayState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateReplayMixin implements ReplayState {

    @Unique
    private long txoptimizations$replayStamp;

    @Unique
    private int txoptimizations$replayEntry;

    @Unique
    private long txoptimizations$submitFrame;

    @Unique
    private int txoptimizations$submitCount;

    @Override
    public long txoptimizations$replayStamp() {
        return this.txoptimizations$replayStamp;
    }

    @Override
    public int txoptimizations$replayEntry() {
        return this.txoptimizations$replayEntry;
    }

    @Override
    public void txoptimizations$setReplay(long stamp, int entry) {
        this.txoptimizations$replayStamp = stamp;
        this.txoptimizations$replayEntry = entry;
    }

    @Override
    public void txoptimizations$countSubmit(long frame) {
        if (this.txoptimizations$submitFrame != frame) {
            this.txoptimizations$submitFrame = frame;
            this.txoptimizations$submitCount = 0;
        }

        this.txoptimizations$submitCount ++;
    }

    @Override
    public int txoptimizations$submitCount() {
        return this.txoptimizations$submitCount;
    }
}
