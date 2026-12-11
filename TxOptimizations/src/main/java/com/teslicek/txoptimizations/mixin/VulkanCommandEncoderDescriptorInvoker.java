package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.backend.vulkan.VulkanCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(VulkanCommandEncoder.class)
public interface VulkanCommandEncoderDescriptorInvoker {

    @Invoker("allocateDescriptorSet")
    long txoptimizations$allocateDescriptorSet(long setLayout);
}
