package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.systems.GpuBackend;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.PreferredGraphicsApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Minecraft.class)
public abstract class ForceVulkanBackendMixin {

    @Shadow
    public Options options;

    @Redirect(
        method = "<init>(Lnet/minecraft/client/main/GameConfig;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/PreferredGraphicsApi;getBackendsToTry()[Lcom/mojang/blaze3d/systems/GpuBackend;"
        )
    )
    private GpuBackend[] txmods$forceVulkan(PreferredGraphicsApi ignored) {
        if (this.options.preferredGraphicsBackend().get() != PreferredGraphicsApi.VULKAN) {
            this.options.preferredGraphicsBackend().set(PreferredGraphicsApi.VULKAN);
            this.options.save();
        }

        return PreferredGraphicsApi.VULKAN.getBackendsToTry();
    }
}
