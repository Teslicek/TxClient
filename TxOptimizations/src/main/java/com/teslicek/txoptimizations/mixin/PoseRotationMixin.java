package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.teslicek.txoptimizations.YRotation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(PoseStack.Pose.class)
public abstract class PoseRotationMixin {

    @Shadow
    @Final
    private Matrix4f pose;

    @Shadow
    @Final
    private Matrix3f normal;

    @Overwrite
    public void rotate(Axis axis, float angle) {
        if (axis == Axis.YP) {
            YRotation.rotate(this.pose, this.normal, angle);
            return;
        }

        axis.rotate(this.pose, angle);
        axis.rotate(this.normal, angle);
    }

    @Overwrite
    public void rotateDegrees(Axis axis, float angle) {
        if (axis == Axis.YP) {
            YRotation.rotate(this.pose, this.normal, angle * (float) (Math.PI / 180.0));
            return;
        }

        axis.rotateDegrees(this.pose, angle);
        axis.rotateDegrees(this.normal, angle);
    }
}
