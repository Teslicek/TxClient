package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.teslicek.txmods.packs.ServerPacks;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PackRepository.class)
public abstract class PackRepositoryServerPackMixin {

    @Shadow
    private Map<String, Pack> available;

    @Inject(method = "rebuildSelected", at = @At(value = "INVOKE", target = "Lcom/google/common/collect/ImmutableList;copyOf(Ljava/util/Collection;)Lcom/google/common/collect/ImmutableList;"))
    private void txmods$placeServerPacks(Collection<String> selectedNames, CallbackInfoReturnable<List<Pack>> info, @Local List<Pack> selected) {
        ServerPacks.place((PackRepository) (Object) this, selected, this.available);
    }
}
