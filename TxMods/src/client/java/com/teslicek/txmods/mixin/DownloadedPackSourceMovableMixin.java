package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txmods.packs.ServerPacks;
import net.minecraft.client.resources.server.DownloadedPackSource;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DownloadedPackSource.class)
public abstract class DownloadedPackSourceMovableMixin {

    @WrapOperation(method = "loadRequestedPacks", at = @At(value = "NEW", target = "net/minecraft/server/packs/repository/Pack"))
    private Pack txmods$movableServerPack(PackLocationInfo location, Pack.ResourcesSupplier resources, Pack.Metadata metadata, PackSelectionConfig selection, Operation<Pack> original) {
        return original.call(location, resources, metadata, ServerPacks.selection(selection));
    }
}
