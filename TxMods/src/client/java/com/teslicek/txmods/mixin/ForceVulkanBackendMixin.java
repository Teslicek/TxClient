package com.teslicek.txmods.mixin;

import com.mojang.renderpearl.api.device.GpuBackend;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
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
            target = "Lnet/minecraft/client/PreferredGraphicsApi;getBackendsToTry()[Lcom/mojang/renderpearl/api/device/GpuBackend;"
        )
    )
    private GpuBackend[] txmods$forceVulkan(PreferredGraphicsApi preferred) {
        TxModsConfig.load();

        if (!TxModsConfig.enabled(Tweak.FORCE_VULKAN))
            return preferred.getBackendsToTry();

        if (this.options.preferredGraphicsBackend().get() != PreferredGraphicsApi.VULKAN) {
            this.options.preferredGraphicsBackend().set(PreferredGraphicsApi.VULKAN);
            this.options.save();
        }

        return PreferredGraphicsApi.VULKAN.getBackendsToTry();
    }
}
