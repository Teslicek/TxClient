package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.DrawScratch;
import com.teslicek.txoptimizations.DrawScratchHolder;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(StagedVertexBuffer.class)
public abstract class StagedVertexBufferScratchMixin implements DrawScratchHolder {

    @Unique
    private DrawScratch txoptimizations$drawScratch;

    @Override
    public DrawScratch txoptimizations$drawScratch() {
        DrawScratch scratch = this.txoptimizations$drawScratch;

        if (scratch != null)
            return scratch;

        scratch                         = new DrawScratch();
        this.txoptimizations$drawScratch = scratch;

        return scratch;
    }
}
