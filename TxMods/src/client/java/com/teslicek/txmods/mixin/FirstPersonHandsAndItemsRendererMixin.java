package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class FirstPersonHandsAndItemsRendererMixin {

    @Unique
    private static final float ANCHOR_X = 0.56F;

    @Unique
    private static final float ANCHOR_Y = -0.52F;

    @Unique
    private static final float ANCHOR_Z = -0.72F;

    @WrapOperation(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/FirstPersonHandsAndItemsRenderer;submitArmWithItem(Lnet/minecraft/client/renderer/state/level/PlayerRenderState;Lnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;I)V"))
    private void txmods$scaleHand(FirstPersonHandsAndItemsRenderer renderer, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, Operation<Void> original) {
        int size = TxModsConfig.handSize();

        if (size == TxModsConfig.HAND_SIZE_MAX) {
            original.call(renderer, playerState, state, partialTicks, xRot, hand, attack, itemStack, inverseArmHeight, poseStack, collector, lightCoords);
            return;
        }

        if (size == TxModsConfig.HAND_SIZE_MIN)
            return;

        HumanoidArm mainArm = playerState.avatarRenderState.mainArm;
        HumanoidArm arm     = hand == InteractionHand.MAIN_HAND ? mainArm : mainArm.getOpposite();
        float       x       = arm == HumanoidArm.RIGHT ? ANCHOR_X : -ANCHOR_X;
        float       scale   = (float) size / TxModsConfig.HAND_SIZE_MAX;

        poseStack.pushPose();
        poseStack.translate(x, ANCHOR_Y, ANCHOR_Z);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(-x, -ANCHOR_Y, -ANCHOR_Z);
        original.call(renderer, playerState, state, partialTicks, xRot, hand, attack, itemStack, inverseArmHeight, poseStack, collector, lightCoords);
        poseStack.popPose();
    }
}
