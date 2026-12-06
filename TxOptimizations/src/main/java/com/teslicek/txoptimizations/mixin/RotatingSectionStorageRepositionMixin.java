package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.SectionGridRecenter;
import com.teslicek.txoptimizations.SectionSubset;
import java.util.stream.IntStream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.RotatingSectionStorage;
import net.minecraft.core.SectionPos;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = RotatingSectionStorage.class, priority = 999)
public abstract class RotatingSectionStorageRepositionMixin<T extends RotatingSectionStorage.Value> {

    @Shadow
    @Final
    private RotatingSectionStorage.Node<T>[] nodes;

    @Shadow
    @Final
    private int radius;

    @Shadow
    @Final
    private int minY;

    @Shadow
    @Final
    private int sectionGridSizeY;

    @Shadow
    @Final
    private int sectionGridSizeXZ;

    @Shadow
    private SectionPos centerSectionPos;

    @Shadow
    protected abstract int getSectionIndex(int x, int y, int z);

    @Unique
    private @Nullable SectionPos txoptimizations$placedCenter;

    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/RotatingSectionStorage$ValueCreator;createValue(IJ)Lnet/minecraft/client/RotatingSectionStorage$Value;"), index = 1, require = 1)
    private long txoptimizations$placeAroundCamera(long sectionNode) {
        if (this.txoptimizations$placedCenter == null)
            this.txoptimizations$placedCenter = SectionPos.of(Minecraft.getInstance().gameRenderer.mainCamera().position());

        SectionPos center = this.txoptimizations$placedCenter;
        int        size   = this.sectionGridSizeXZ;

        return SectionPos.asLong(txoptimizations$sectionAt(SectionPos.x(sectionNode), center.x() - this.radius, size), SectionPos.y(sectionNode), txoptimizations$sectionAt(SectionPos.z(sectionNode), center.z() - this.radius, size));
    }

    @Overwrite
    public boolean repositionCenter(SectionPos newCenterSectionPos) {
        if (newCenterSectionPos.equals(this.centerSectionPos))
            return false;

        SectionPos previous = this.centerSectionPos;
        int        lowestX  = newCenterSectionPos.x() - this.radius;
        int        lowestZ  = newCenterSectionPos.z() - this.radius;

        SectionSubset.DIRTY.beginChange();

        if (this.txoptimizations$placedCenter != null)
            this.txoptimizations$moveFromPlacement(newCenterSectionPos, lowestX, lowestZ);
        else if (Math.abs((long) newCenterSectionPos.x() - previous.x()) < this.sectionGridSizeXZ && Math.abs((long) newCenterSectionPos.z() - previous.z()) < this.sectionGridSizeXZ)
            this.txoptimizations$moveShifted(lowestX, lowestZ, previous.x() - this.radius, previous.z() - this.radius);
        else
            this.txoptimizations$moveAll(lowestX, lowestZ);

        this.centerSectionPos = newCenterSectionPos;
        ((SectionGridRecenter) (Object) this).txoptimizations$recenterWindow();
        SectionSubset.DIRTY.endChange();

        return true;
    }

    @Unique
    private void txoptimizations$moveFromPlacement(SectionPos newCenterSectionPos, int lowestX, int lowestZ) {
        SectionPos placed = this.txoptimizations$placedCenter;

        this.txoptimizations$placedCenter = null;

        if (placed.x() != newCenterSectionPos.x() || placed.z() != newCenterSectionPos.z())
            this.txoptimizations$moveAll(lowestX, lowestZ);
    }

    @Unique
    private void txoptimizations$moveAll(int lowestX, int lowestZ) {
        int size = this.sectionGridSizeXZ;

        IntStream.range(0, size).parallel().forEach(gridZ -> this.txoptimizations$moveRow(gridZ, lowestX, txoptimizations$sectionAt(gridZ, lowestZ, size)));
    }

    @Unique
    private void txoptimizations$moveRow(int gridZ, int lowestX, int sectionZ) {
        int size     = this.sectionGridSizeXZ;
        int sectionX = txoptimizations$sectionAt(0, lowestX, size);

        for (int gridX = 0; gridX < size; gridX ++) {
            for (int gridY = 0; gridY < this.sectionGridSizeY; gridY ++)
                this.txoptimizations$move(this.nodes[this.getSectionIndex(gridX, gridY, gridZ)].value(), SectionPos.asLong(sectionX, this.minY + gridY, sectionZ));

            sectionX = txoptimizations$nextSection(sectionX, lowestX, size);
        }
    }

    @Unique
    private void txoptimizations$moveShifted(int lowestX, int lowestZ, int previousLowestX, int previousLowestZ) {
        int size           = this.sectionGridSizeXZ;
        int firstZ         = txoptimizations$sectionAt(0, lowestZ, size);
        int firstPreviousZ = txoptimizations$sectionAt(0, previousLowestZ, size);
        int sectionX       = txoptimizations$sectionAt(0, lowestX, size);
        int previousX      = txoptimizations$sectionAt(0, previousLowestX, size);

        for (int gridX = 0; gridX < size; gridX ++) {
            boolean columnMoved = sectionX != previousX;
            int     sectionZ    = firstZ;
            int     previousZ   = firstPreviousZ;

            for (int gridZ = 0; gridZ < size; gridZ ++) {
                if (columnMoved || sectionZ != previousZ)
                    this.txoptimizations$moveColumn(gridX, gridZ, sectionX, sectionZ, previousX, previousZ);

                sectionZ  = txoptimizations$nextSection(sectionZ, lowestZ, size);
                previousZ = txoptimizations$nextSection(previousZ, previousLowestZ, size);
            }

            sectionX  = txoptimizations$nextSection(sectionX, lowestX, size);
            previousX = txoptimizations$nextSection(previousX, previousLowestX, size);
        }
    }

    @Unique
    private void txoptimizations$moveColumn(int gridX, int gridZ, int sectionX, int sectionZ, int previousX, int previousZ) {
        for (int gridY = 0; gridY < this.sectionGridSizeY; gridY ++) {
            int  sectionY = this.minY + gridY;
            T    value    = this.nodes[this.getSectionIndex(gridX, gridY, gridZ)].value();
            long current  = value.getSectionNode();

            if (current != SectionPos.asLong(previousX, sectionY, previousZ))
                throw new IllegalStateException("Section grid slot " + gridX + "," + gridY + "," + gridZ + " holds " + SectionPos.of(current) + " instead of " + SectionPos.of(previousX, sectionY, previousZ) + " before moving to " + SectionPos.of(sectionX, sectionY, sectionZ));

            this.txoptimizations$move(value, SectionPos.asLong(sectionX, sectionY, sectionZ));
        }
    }

    @Unique
    private void txoptimizations$move(T value, long sectionNode) {
        if (value.getSectionNode() != sectionNode)
            value.setSectionNode(sectionNode);
    }

    @Unique
    private static int txoptimizations$sectionAt(int grid, int lowest, int size) {
        return lowest + Math.floorMod(grid - lowest, size);
    }

    @Unique
    private static int txoptimizations$nextSection(int section, int lowest, int size) {
        return section + 1 == lowest + size ? lowest : section + 1;
    }
}
