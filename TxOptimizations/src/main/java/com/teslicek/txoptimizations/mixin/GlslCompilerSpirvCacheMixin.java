package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.pipeline.GlslCompiler;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.device.DeviceInfo;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.teslicek.txoptimizations.SpirvCache;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import net.minecraft.client.renderer.ShaderDefines;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(GlslCompiler.class)
public abstract class GlslCompilerSpirvCacheMixin {

    @WrapMethod(method = "compileToSpv")
    private ByteBuffer txoptimizations$cacheSpirv(String name, String source, ShaderType type, ShaderDefines shaderDefines, ShaderSource shaderSource, DeviceInfo deviceInfo, Operation<ByteBuffer> original) {
        if (!(shaderSource instanceof ShaderManager.Configs configs))
            return original.call(name, source, type, shaderDefines, shaderSource, deviceInfo);

        Path file = SpirvCache.file(deviceInfo, name, source, type, shaderDefines, configs);

        return SpirvCache.load(file, () -> original.call(name, source, type, shaderDefines, shaderSource, deviceInfo));
    }
}
