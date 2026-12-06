package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txoptimizations.VanillaJarEntry;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.resources.RegistryLoadTask$PendingRegistration")
public abstract class RegistryLoadTaskKnownPackMixin {

    @WrapOperation(method = "findAndLoadFromResource", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/resources/ResourceProvider;getResource(Lnet/minecraft/resources/Identifier;)Ljava/util/Optional;"))
    private static Optional<Resource> txoptimizations$rememberVanillaJarContent(ResourceProvider provider, Identifier location, Operation<Optional<Resource>> original) {
        Optional<Resource> resource = original.call(provider, location);

        resource.ifPresent(VanillaJarEntry::rememberContent);

        return resource;
    }
}
