package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityFlameRotationMixin {

    @Unique
    private volatile @Nullable FlameRotation txoptimizations$flameRotation;

    @WrapOperation(method = "submit", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;rotationAroundAxis(Lorg/joml/Vector3fc;Lorg/joml/Quaternionf;Lorg/joml/Quaternionf;)Lorg/joml/Quaternionf;"), require = 1)
    private Quaternionf txoptimizations$shareFlameRotation(Vector3fc axis, Quaternionf orientation, Quaternionf output, Operation<Quaternionf> original) {
        if (axis != Mth.Y_AXIS)
            return original.call(axis, orientation, output);

        FlameRotation last = this.txoptimizations$flameRotation;

        if (last != null && last.camera().equals(orientation))
            return last.rotation();

        Quaternionf rotation = original.call(axis, orientation, output);

        this.txoptimizations$flameRotation = new FlameRotation(new Quaternionf(orientation), rotation);

        return rotation;
    }

    @Unique
    private record FlameRotation(Quaternionf camera, Quaternionf rotation) {
    }
}
