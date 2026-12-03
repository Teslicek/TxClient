package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.VillagerTextureSlot;
import com.teslicek.txoptimizations.VillagerTextures;
import net.minecraft.world.entity.npc.villager.VillagerData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(VillagerData.class)
public abstract class VillagerDataTexturesMixin implements VillagerTextureSlot {

    @Unique
    private Object txoptimizations$layer;

    @Unique
    private boolean txoptimizations$baby;

    @Unique
    private VillagerTextures txoptimizations$textures;

    @Override
    public VillagerTextures txoptimizations$getTextures(Object layer, boolean baby) {
        return this.txoptimizations$layer == layer && this.txoptimizations$baby == baby ? this.txoptimizations$textures : null;
    }

    @Override
    public void txoptimizations$setTextures(Object layer, boolean baby, VillagerTextures textures) {
        this.txoptimizations$layer    = layer;
        this.txoptimizations$baby     = baby;
        this.txoptimizations$textures = textures;
    }
}
