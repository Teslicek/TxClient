package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.BlockEntityLight;
import com.teslicek.txoptimizations.CachedEntityLight;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(Entity.class)
public abstract class EntityLightCacheMixin implements CachedEntityLight {

    @Unique
    private long txoptimizations$skyPosition;

    @Unique
    private int txoptimizations$skyGeneration;

    @Unique
    private int txoptimizations$skyBrightness;

    @Unique
    private long txoptimizations$blockPosition;

    @Unique
    private int txoptimizations$blockGeneration;

    @Unique
    private int txoptimizations$blockBrightness;

    @Override
    public int txoptimizations$cachedBrightness(LightLayer layer, long position, int generation) {
        if (layer == LightLayer.SKY)
            return position == this.txoptimizations$skyPosition && generation == this.txoptimizations$skyGeneration ? this.txoptimizations$skyBrightness : BlockEntityLight.NOT_CACHED;

        return position == this.txoptimizations$blockPosition && generation == this.txoptimizations$blockGeneration ? this.txoptimizations$blockBrightness : BlockEntityLight.NOT_CACHED;
    }

    @Override
    public void txoptimizations$cacheBrightness(LightLayer layer, long position, int generation, int brightness) {
        if (layer == LightLayer.SKY) {
            this.txoptimizations$skyPosition   = position;
            this.txoptimizations$skyGeneration = generation;
            this.txoptimizations$skyBrightness = brightness;

            return;
        }

        this.txoptimizations$blockPosition   = position;
        this.txoptimizations$blockGeneration = generation;
        this.txoptimizations$blockBrightness = brightness;
    }
}
