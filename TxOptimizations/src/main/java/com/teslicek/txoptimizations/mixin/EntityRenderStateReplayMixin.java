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
    private long txoptimizations$splitReplayStamp;

    @Unique
    private int txoptimizations$splitReplayEntry;

    @Unique
    private long txoptimizations$submitFrame;

    @Unique
    private int txoptimizations$submitCount;

    @Override
    public long txoptimizations$replayStamp(int lane) {
        return lane == ReplayState.RENDER ? this.txoptimizations$replayStamp : this.txoptimizations$splitReplayStamp;
    }

    @Override
    public int txoptimizations$replayEntry(int lane) {
        return lane == ReplayState.RENDER ? this.txoptimizations$replayEntry : this.txoptimizations$splitReplayEntry;
    }

    @Override
    public void txoptimizations$setReplay(int lane, long stamp, int entry) {
        if (lane == ReplayState.RENDER) {
            this.txoptimizations$replayStamp = stamp;
            this.txoptimizations$replayEntry = entry;

            return;
        }

        this.txoptimizations$splitReplayStamp = stamp;
        this.txoptimizations$splitReplayEntry = entry;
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
