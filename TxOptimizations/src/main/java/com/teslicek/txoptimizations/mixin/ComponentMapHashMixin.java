package com.teslicek.txoptimizations.mixin;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.core.component.DataComponentType;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(targets = "net.minecraft.core.component.DataComponentMap$Builder$SimpleMap", priority = 999)
public abstract class ComponentMapHashMixin {

    @Shadow
    @Final
    private Reference2ObjectMap<DataComponentType<?>, Object> map;

    @Unique
    private int txoptimizations$hash;

    @Unique
    private boolean txoptimizations$hashIsZero;

    @Overwrite
    public final int hashCode() {
        int hash = this.txoptimizations$hash;

        if (hash != 0 || this.txoptimizations$hashIsZero)
            return hash;

        hash = this.map.hashCode();

        if (hash == 0)
            this.txoptimizations$hashIsZero = true;
        else
            this.txoptimizations$hash = hash;

        return hash;
    }
}
