package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyTags;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.world.item.crafting.display.SlotDisplay$TagSlotDisplay")
public abstract class TagSlotDisplayMixin {

    @Redirect(method = "<clinit>", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/ByteBufCodecs;holderSet(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<RegistryFriendlyByteBuf, HolderSet<Item>> txversionspoof$legacyTags(ResourceKey<? extends Registry<Item>> registry) {
        return LegacyTags.tagWhenLegacy(ByteBufCodecs.holderSet(Registries.ITEM), Registries.ITEM);
    }
}
