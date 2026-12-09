package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.ClientClock;
import com.teslicek.txoptimizations.ParticleBaseLight;
import com.teslicek.txoptimizations.ParticleLightShare;
import com.teslicek.txoptimizations.RenderThreadStack;
import com.teslicek.txoptimizations.SectionChanges;
import net.minecraft.client.SectionUpdateTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(value = Particle.class, priority = 999)
public abstract class ParticleLightCacheMixin implements ParticleBaseLight {

    @Unique
    private static final int UNLOADED_LIGHT = 15728640;

    @Shadow
    @Final
    protected ClientLevel level;

    @Shadow
    protected double x;

    @Shadow
    protected double y;

    @Shadow
    protected double z;

    @Unique
    private static final BlockPos.MutableBlockPos LIGHT_POS = new BlockPos.MutableBlockPos();

    @Unique
    private int txoptimizations$lightChanges = -1;

    @Unique
    private double txoptimizations$lightX;

    @Unique
    private double txoptimizations$lightY;

    @Unique
    private double txoptimizations$lightZ;

    @Unique
    private int txoptimizations$light;

    @Unique
    private SectionUpdateTracker.@Nullable SectionDirtyState txoptimizations$lightSection;

    @Unique
    private int txoptimizations$lightSectionChanges;

    @Overwrite
    protected int getLightCoords(float partialTick) {
        return this.txoptimizations$baseLight();
    }

    @Override
    public void txoptimizations$warmBaseLight() {
        this.txoptimizations$baseLight();
    }

    @Unique
    private int txoptimizations$baseLight() {
        int     changes = ClientClock.worldChanges();
        boolean warmed  = this.txoptimizations$lightChanges != -1 && this.txoptimizations$lightX == this.x && this.txoptimizations$lightY == this.y && this.txoptimizations$lightZ == this.z;

        if (warmed && this.txoptimizations$lightChanges == changes)
            return this.txoptimizations$light;

        if (!RenderThreadStack.isMain()) {
            if (!warmed)
                throw new IllegalStateException("Particle light for " + this + " was not warmed on the main thread before it was read on " + Thread.currentThread().getName());

            return this.txoptimizations$light;
        }

        BlockPos                               pos     = LIGHT_POS.set(this.x, this.y, this.z);
        SectionUpdateTracker.SectionDirtyState section = SectionChanges.state(SectionPos.asLong(pos));

        if (warmed && section != null && section == this.txoptimizations$lightSection && ((SectionChanges) section).txoptimizations$changes() == this.txoptimizations$lightSectionChanges) {
            this.txoptimizations$lightChanges = changes;

            return this.txoptimizations$light;
        }

        this.txoptimizations$lightSection = section;

        if (section != null)
            this.txoptimizations$lightSectionChanges = ((SectionChanges) section).txoptimizations$changes();

        this.txoptimizations$lightChanges = changes;
        this.txoptimizations$lightX       = this.x;
        this.txoptimizations$lightY       = this.y;
        this.txoptimizations$lightZ       = this.z;
        this.txoptimizations$light        = ParticleLightShare.isActive() ? this.txoptimizations$sharedLight(pos) : this.txoptimizations$lookUpLight(pos);

        return this.txoptimizations$light;
    }

    @Unique
    private int txoptimizations$sharedLight(BlockPos pos) {
        long block = pos.asLong();
        int  light = ParticleLightShare.find(block);

        if (!ParticleLightShare.isMissing(light))
            return light;

        light = this.txoptimizations$lookUpLight(pos);
        ParticleLightShare.store(block, light);

        return light;
    }

    @Unique
    private int txoptimizations$lookUpLight(BlockPos pos) {
        return this.level.hasChunkAt(pos) ? LightCoordsUtil.getLightCoords(this.level, pos) : UNLOADED_LIGHT;
    }
}
