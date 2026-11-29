package com.teslicek.txmods.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.teslicek.txmods.ClientEvents;
import com.teslicek.txmods.packs.ServerPacks;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Options.class)
public abstract class OptionsMixin {

    @Unique
    private static final int FOV_MIN = 30;

    @Unique
    private static final int VANILLA_FOV_MAX = 110;

    @Unique
    private static final int FOV_MAX = 150;

    @Shadow
    @Final
    @Mutable
    public KeyMapping[] keyMappings;

    @Inject(method = "load", at = @At("HEAD"))
    private void txmods$addKeyMappings(CallbackInfo info) {
        this.keyMappings = ClientEvents.withKeys(this.keyMappings);
    }

    @WrapOperation(method = "<init>", at = @At(value = "NEW", target = "(II)Lnet/minecraft/client/OptionInstance$IntRange;"))
    private OptionInstance.IntRange txmods$widenFov(int min, int max, Operation<OptionInstance.IntRange> original) {
        return original.call(min, min == FOV_MIN && max == VANILLA_FOV_MAX ? FOV_MAX : max);
    }

    @WrapOperation(method = "updateResourcePacks", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/packs/repository/Pack;isFixedPosition()Z"))
    private boolean txmods$keepServerPacksOutOfOptions(Pack pack, Operation<Boolean> original) {
        return original.call(pack) || ServerPacks.movable(pack);
    }

    @ModifyExpressionValue(method = "updateResourcePacks", at = @At(value = "INVOKE", target = "Ljava/util/List;equals(Ljava/lang/Object;)Z"))
    private boolean txmods$reloadMovedServerPacks(boolean unchanged) {
        boolean moved = ServerPacks.takeChange();

        return unchanged && !moved;
    }
}
