package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.SpoofSettings;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelExtractor.class)
public abstract class LevelExtractorSwingMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "extractPlayerState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/FirstPersonHandsAndItems;extractRenderState(Lnet/minecraft/client/player/LocalPlayer;FLnet/minecraft/client/renderer/state/level/FirstPersonHandsAndItemsRenderState;)V", shift = At.Shift.AFTER))
    private void txversionspoof$swingShownItem(Camera camera, DeltaTracker deltaTracker, float worldPartialTicks, PlayerRenderState state, CallbackInfo ci) {
        AvatarRenderState             avatar = state.avatarRenderState;
        LivingEntity.SwingDescription swing  = avatar.currentSwing;

        if (swing == null || !SpoofSettings.movement() || !this.minecraft.options.getCameraType().isFirstPerson())
            return;

        FirstPersonHandsAndItemsRenderState hands     = state.firstPersonHandsAndItems;
        ItemStack                           shown     = swing.hand() == InteractionHand.MAIN_HAND ? hands.mainHandItem : hands.offHandItem;
        SwingAnimation                      animation = shown.getAttackAnimation();

        if (animation.equals(swing.animation()))
            return;

        avatar.currentSwing = new LivingEntity.SwingDescription(swing.hand(), animation, swing.durationTicks());
    }
}
