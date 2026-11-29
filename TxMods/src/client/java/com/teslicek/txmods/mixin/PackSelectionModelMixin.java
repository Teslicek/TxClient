package com.teslicek.txmods.mixin;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.packs.ServerPacks;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PackSelectionModel.class)
public abstract class PackSelectionModelMixin {

    @Shadow
    @Final
    private List<Pack> selected;

    @Shadow
    @Final
    private List<Pack> unselected;

    @Shadow
    @Final
    private PackRepository repository;

    @Inject(method = {"<init>", "findNewPacks"}, at = @At("RETURN"))
    private void txmods$hideModPacks(CallbackInfo info) {
        if (!TxModsConfig.enabled(Tweak.CLEAN_SCREENS))
            return;

        this.selected.removeIf(PackSelectionModelMixin::txmods$modPack);
        this.unselected.removeIf(PackSelectionModelMixin::txmods$modPack);
    }

    @Inject(method = "commit", at = @At(value = "INVOKE", target = "Ljava/util/function/Consumer;accept(Ljava/lang/Object;)V"))
    private void txmods$rememberServerPacks(CallbackInfo info) {
        ServerPacks.remember(this.repository);
    }

    @Unique
    private static boolean txmods$modPack(Pack pack) {
        return pack.isRequired() && pack.isFixedPosition() && FabricLoader.getInstance().isModLoaded(pack.getId());
    }
}
