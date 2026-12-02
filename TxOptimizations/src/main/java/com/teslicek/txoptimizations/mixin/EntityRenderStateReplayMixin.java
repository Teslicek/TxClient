package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ReplayState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(EntityRenderState.class)
public abstract class EntityRenderStateReplayMixin implements ReplayState {

    @Unique
    private long txoptimizations$replayStamp;

    @Unique
    private @Nullable Object txoptimizations$replayModel;

    @Unique
    private int txoptimizations$replayEntry;

    @Override
    public long txoptimizations$replayStamp() {
        return this.txoptimizations$replayStamp;
    }

    @Override
    public @Nullable Object txoptimizations$replayModel() {
        return this.txoptimizations$replayModel;
    }

    @Override
    public int txoptimizations$replayEntry() {
        return this.txoptimizations$replayEntry;
    }

    @Override
    public void txoptimizations$setReplay(long stamp, Object model, int entry) {
        this.txoptimizations$replayStamp = stamp;
        this.txoptimizations$replayModel = model;
        this.txoptimizations$replayEntry = entry;
    }
}
