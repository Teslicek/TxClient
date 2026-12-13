package com.teslicek.txoptimizations;

import net.minecraft.world.level.LightLayer;

public interface CachedEntityLight {

    int txoptimizations$cachedBrightness(LightLayer layer, long position, int generation);

    void txoptimizations$cacheBrightness(LightLayer layer, long position, int generation, int brightness);
}
