package com.teslicek.txoptimizations;

import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.commands.RenderPassDescriptor;
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import com.mojang.renderpearl.frontend.FrontendCommandEncoder;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderPassLayouts;
import org.jspecify.annotations.Nullable;

public interface HeldMainPass {

    @Nullable GpuTextureView txoptimizations$heldDepthFor(GpuTextureView color);

    static @Nullable GpuTextureView depthFor(CommandEncoder encoder, RenderPassLayout layout, GpuTextureView color, GpuTextureView[] others) {
        if (layout != RenderPassLayouts.COLOR_ONLY || others.length != 0 || !(encoder instanceof FrontendCommandEncoder frontend) || !(frontend.backend() instanceof HeldMainPass held))
            return null;

        return held.txoptimizations$heldDepthFor(color);
    }

    static RenderPass resume(CommandEncoder encoder, Supplier<String> label, GpuTextureView color, GpuTextureView depth) {
        RenderPassDescriptor.Builder builder = RenderPassDescriptor.builder(label, RenderPassLayouts.COLOR_DEPTH);

        builder.withAttachment(color);
        builder.withAttachment(depth);

        return encoder.createRenderPass(builder.build());
    }
}
