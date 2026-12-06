package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txoptimizations.VanillaJarEntry;
import java.io.InputStream;
import java.nio.file.Path;
import net.minecraft.server.packs.FixedPathPackResources;
import net.minecraft.server.packs.resources.IoSupplier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FixedPathPackResources.class)
public abstract class FixedPathPackResourcesJarEntryMixin {

    @WrapOperation(method = "lambda$getResource$0", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/IoSupplier;create(Ljava/nio/file/Path;)Lnet/minecraft/server/packs/resources/IoSupplier;"))
    private IoSupplier<InputStream> txoptimizations$markVanillaJarEntry(Path path, Operation<IoSupplier<InputStream>> original) {
        if (!VanillaJarEntry.isVanillaJarPath(path))
            return original.call(path);

        return new VanillaJarEntry(path);
    }
}
