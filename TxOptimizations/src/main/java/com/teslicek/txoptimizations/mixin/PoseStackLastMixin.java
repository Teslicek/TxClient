package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import java.util.NoSuchElementException;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PoseStack.class)
public abstract class PoseStackLastMixin {

    @Shadow
    @Final
    private List<PoseStack.Pose> poses;

    @Shadow
    private int lastIndex;

    @Unique
    private PoseStack.Pose txoptimizations$last;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$rememberFirst(CallbackInfo ci) {
        this.txoptimizations$last = this.poses.getFirst();
    }

    @Overwrite
    public void pushPose() {
        PoseStack.Pose lastPose = this.txoptimizations$last;
        PoseStack.Pose next;

        this.lastIndex ++;

        if (this.lastIndex >= this.poses.size()) {
            next = lastPose.copy();
            this.poses.add(next);
        } else {
            next = this.poses.get(this.lastIndex);
            next.set(lastPose);
        }

        this.txoptimizations$last = next;
    }

    @Overwrite
    public void popPose() {
        if (this.lastIndex == 0)
            throw new NoSuchElementException();

        this.lastIndex --;
        this.txoptimizations$last = this.poses.get(this.lastIndex);
    }

    @Overwrite
    public PoseStack.Pose last() {
        return this.txoptimizations$last;
    }
}
