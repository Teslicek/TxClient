package com.teslicek.txversionspoof.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.teslicek.txversionspoof.LegacyPackShaders;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.client.resources.server.PackReloadConfig;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DownloadedPackSource.class)
public abstract class DownloadedPackSourceMixin {

    @WrapOperation(method = "loadRequestedPacks", at = @At(value = "NEW", target = "net/minecraft/server/packs/repository/Pack"))
    private Pack txversionspoof$dropLegacyShaders(PackLocationInfo location, Pack.ResourcesSupplier resources, Pack.Metadata metadata, PackSelectionConfig selection, Operation<Pack> original, @Local PackReloadConfig.IdAndPath pack) {
        if (metadata.compatibility().isCompatible() || !LegacyPackShaders.spoofed(pack.id()))
            return original.call(location, resources, metadata, selection);

        return original.call(location, LegacyPackShaders.withoutShaders(location, resources), metadata, selection);
    }
}
