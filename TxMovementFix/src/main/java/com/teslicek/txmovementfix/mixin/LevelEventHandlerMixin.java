package com.teslicek.txmovementfix.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelEventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.LevelEvent;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelEventHandler.class)
public abstract class LevelEventHandlerMixin {

    @Shadow
    @Final
    private ClientLevel level;

    @Inject(method = "levelEvent", at = @At("HEAD"), cancellable = true)
    private void txmovementfix$legacyPotionSplashSound(int type, BlockPos pos, int data, CallbackInfo ci) {
        if (type == LevelEvent.SOUND_SPELL_POTION_SPLASH || type == LevelEvent.SOUND_INSTANT_POTION_SPLASH) {
            ci.cancel();
            return;
        }

        if (type != LevelEvent.PARTICLES_SPELL_POTION_SPLASH && type != LevelEvent.PARTICLES_INSTANT_POTION_SPLASH)
            return;

        this.level.playLocalSound(pos, SoundEvents.SPLASH_POTION_BREAK, SoundSource.NEUTRAL, 1.0F, this.level.getRandom().nextFloat() * 0.1F + 0.9F, false);
    }
}
