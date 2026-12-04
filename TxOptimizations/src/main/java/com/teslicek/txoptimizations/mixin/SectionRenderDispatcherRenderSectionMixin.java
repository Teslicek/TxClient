package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.BuiltSection;
import com.teslicek.txoptimizations.BuiltSections;
import com.teslicek.txoptimizations.DeferredMeshRelease;
import com.teslicek.txoptimizations.DrawRecordHolder;
import com.teslicek.txoptimizations.DrawRecords;
import com.teslicek.txoptimizations.NeighborMark;
import com.teslicek.txoptimizations.OccluderChanges;
import com.teslicek.txoptimizations.SectionDrawRecord;
import com.teslicek.txoptimizations.SectionMark;
import com.teslicek.txoptimizations.SectionMeshReleases;
import com.teslicek.txoptimizations.SectionSubset;
import com.teslicek.txoptimizations.SectionTaskSource;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.client.renderer.Octree;
import net.minecraft.client.renderer.chunk.CompiledSectionMesh;
import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionMesh;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SectionRenderDispatcher.RenderSection.class, priority = 999)
public abstract class SectionRenderDispatcherRenderSectionMixin implements SectionDrawRecord, SectionMark, NeighborMark, Octree.Node, DeferredMeshRelease, BuiltSection, SectionTaskSource {

    @Shadow
    private SectionRenderDispatcher.RenderSection.SectionTask createCompileTask(RenderSectionRegion region) {
        throw new AssertionError();
    }

    @Override
    public SectionRenderDispatcher.RenderSection.SectionTask txoptimizations$createTask(RenderSectionRegion region) {
        return this.createCompileTask(region);
    }

    @Redirect(method = "setSectionMesh", at = @At(value = "INVOKE", target = "Ljava/util/concurrent/atomic/AtomicReference;getAndSet(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object txoptimizations$countBlockEntityMesh(AtomicReference<SectionMesh> sectionMesh, Object mesh) {
        SectionMesh next = (SectionMesh) mesh;

        if (next.getRenderableBlockEntities().isEmpty())
            return sectionMesh.getAndSet(next);

        SectionSubset.BLOCK_ENTITIES.beginChange();

        SectionMesh previous = sectionMesh.getAndSet(next);

        SectionSubset.BLOCK_ENTITIES.endChange();

        return previous;
    }

    @Unique
    private volatile int @Nullable [] txoptimizations$drawRecord;

    @Unique
    private volatile boolean txoptimizations$translucentGeometry;

    @Shadow
    public abstract SectionMesh getSectionMesh();

    @Shadow
    public abstract long getSectionNode();

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$readInitialRecord(CallbackInfo ci) {
        this.txoptimizations$readRecord();
    }

    @Inject(method = "setSectionMesh", at = @At("RETURN"))
    private void txoptimizations$readNewRecord(CallbackInfoReturnable<?> cir) {
        this.txoptimizations$readRecord();
    }

    @Shadow
    @Final
    private AtomicReference<SectionMesh> sectionMesh;

    @Shadow
    private long uploadedTime;

    @Shadow
    private void cancelTasks() {
        throw new AssertionError();
    }

    @Unique
    private boolean txoptimizations$built;

    @Inject(method = "createCompileTask", at = @At("HEAD"), require = 1)
    private void txoptimizations$rememberBuilt(CallbackInfoReturnable<?> cir) {
        if (this.txoptimizations$built)
            return;

        this.txoptimizations$built = true;
        ((BuiltSections) this.this$0).txoptimizations$add(this);
    }

    @Override
    public void txoptimizations$forget() {
        this.txoptimizations$built = false;
    }

    @Override
    public void txoptimizations$cancel() {
        this.cancelTasks();
    }

    @Overwrite
    public void reset() {
        this.cancelTasks();

        if (this.sectionMesh.getAndSet(CompiledSectionMesh.UNCOMPILED) instanceof CompiledSectionMesh mesh)
            this.txoptimizations$releaseLater(mesh);

        this.uploadedTime = 0L;

        if (this.txoptimizations$drawRecord != null || this.txoptimizations$translucentGeometry)
            this.txoptimizations$readRecord();
    }

    @Override
    public int @Nullable [] txoptimizations$sectionDrawRecord() {
        return this.txoptimizations$drawRecord;
    }

    @Override
    public boolean txoptimizations$hasTranslucentGeometry() {
        return this.txoptimizations$translucentGeometry;
    }

    @Unique
    private void txoptimizations$readRecord() {
        int[]       previous = this.txoptimizations$drawRecord;
        SectionMesh mesh;

        do {
            mesh                                     = this.getSectionMesh();
            this.txoptimizations$drawRecord          = mesh instanceof DrawRecordHolder holder ? holder.txoptimizations$drawRecord() : null;
            this.txoptimizations$translucentGeometry = mesh.hasTranslucentGeometry();
            DrawRecords.recordReplaced();
        } while (this.getSectionMesh() != mesh);

        if (previous != null && previous != this.txoptimizations$drawRecord && DrawRecords.occludes(previous))
            OccluderChanges.add(this.getSectionNode());
    }

    @Unique
    private int txoptimizations$subsetMark;

    @Override
    public int txoptimizations$getSubsetMark() {
        return this.txoptimizations$subsetMark;
    }

    @Override
    public void txoptimizations$setSubsetMark(int mark) {
        this.txoptimizations$subsetMark = mark;
    }

    @Unique
    private long txoptimizations$missingNeighborsNode;

    @Unique
    private int txoptimizations$missingNeighborsGeneration;

    @Override
    public long txoptimizations$getMissingNeighborsNode() {
        return this.txoptimizations$missingNeighborsNode;
    }

    @Override
    public int txoptimizations$getMissingNeighborsGeneration() {
        return this.txoptimizations$missingNeighborsGeneration;
    }

    @Override
    public void txoptimizations$markMissingNeighbors(long sectionNode, int generation) {
        this.txoptimizations$missingNeighborsNode       = sectionNode;
        this.txoptimizations$missingNeighborsGeneration = generation;
    }

    @Shadow
    public abstract AABB getBoundingBox();

    @Override
    public void visitNodes(Octree.OctreeVisitor visitor, boolean skipFrustumCheck, Frustum frustum, int depth, int closeDistance, boolean isClose) {
        throw new UnsupportedOperationException("Octree leaf sections are visited by the branch that holds them");
    }

    @Override
    public SectionRenderDispatcher.RenderSection getSection() {
        return (SectionRenderDispatcher.RenderSection) (Object) this;
    }

    @Override
    public AABB getAABB() {
        return this.getBoundingBox();
    }

    @Shadow
    @Final
    SectionRenderDispatcher this$0;

    @Shadow
    private void releaseSectionMesh(SectionMesh oldMesh) {
        throw new AssertionError();
    }

    @Override
    public void txoptimizations$releaseLater(SectionMesh mesh) {
        ((SectionMeshReleases) this.this$0).txoptimizations$releaseOnRenderThread(() -> this.releaseSectionMesh(mesh));
    }
}
