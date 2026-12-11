package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.resources.ResourceKey;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DebugScreenEntryList.class)
public abstract class DebugScreenEntryListLookupMixin {

    @Shadow
    private long currentlyEnabledVersion;

    @Unique
    private final Set<ResourceKey<DebugScreenEntry>> txoptimizations$enabledLookup = new HashSet<>();

    @Unique
    private long txoptimizations$enabledLookupVersion = -1L;

    @Unique
    private List<ResourceKey<DebugScreenEntry>> txoptimizations$enabledCopy;

    @Unique
    private long txoptimizations$enabledCopyVersion = -1L;

    @WrapOperation(method = "getCurrentlyEnabled", at = @At(value = "INVOKE", target = "Ljava/util/List;copyOf(Ljava/util/Collection;)Ljava/util/List;"))
    private List<ResourceKey<DebugScreenEntry>> txoptimizations$reuseEnabledCopy(Collection<ResourceKey<DebugScreenEntry>> currentlyEnabled, Operation<List<ResourceKey<DebugScreenEntry>>> original) {
        if (this.txoptimizations$enabledCopyVersion != this.currentlyEnabledVersion) {
            this.txoptimizations$enabledCopy        = original.call(currentlyEnabled);
            this.txoptimizations$enabledCopyVersion = this.currentlyEnabledVersion;
        }

        return this.txoptimizations$enabledCopy;
    }

    @WrapOperation(method = "isCurrentlyEnabled", at = @At(value = "INVOKE", target = "Ljava/util/List;contains(Ljava/lang/Object;)Z"))
    private boolean txoptimizations$lookupEnabled(List<ResourceKey<DebugScreenEntry>> currentlyEnabled, Object id, Operation<Boolean> original) {
        if (this.txoptimizations$enabledLookupVersion != this.currentlyEnabledVersion) {
            this.txoptimizations$enabledLookup.clear();
            this.txoptimizations$enabledLookup.addAll(currentlyEnabled);
            this.txoptimizations$enabledLookupVersion = this.currentlyEnabledVersion;
        }

        return this.txoptimizations$enabledLookup.contains(id);
    }
}
