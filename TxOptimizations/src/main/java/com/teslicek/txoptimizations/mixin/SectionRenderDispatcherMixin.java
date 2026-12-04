package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.StagingBuffer;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.teslicek.txoptimizations.BuiltSection;
import com.teslicek.txoptimizations.BuiltSections;
import com.teslicek.txoptimizations.CompactTerrain;
import com.teslicek.txoptimizations.SectionAllocations;
import com.teslicek.txoptimizations.SectionBatches;
import com.teslicek.txoptimizations.SectionLayers;
import com.teslicek.txoptimizations.SectionMeshReleases;
import com.teslicek.txoptimizations.UberBufferSlot;
import com.teslicek.txoptimizations.UrgentWork;
import com.teslicek.txoptimizations.WorkSlice;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.client.renderer.SectionBufferBuilderPack;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SectionRenderDispatcher.class)
public abstract class SectionRenderDispatcherMixin implements SectionMeshReleases, BuiltSections, SectionBatches {

    @Unique
    private static final long TXOPTIMIZATIONS$UPLOAD_WAIT_NANOS = 100_000L;

    @Unique
    private static final ThreadLocal<SectionBufferBuilderPack> TXOPTIMIZATIONS$HELPER_BUFFERS = ThreadLocal.withInitial(SectionBufferBuilderPack::new);

    @Shadow
    @Final
    private SectionBufferBuilderPack fixedBuffers;

    @Shadow
    @Final
    private ReentrantLock copyLock;

    @Shadow
    public abstract void uploadTerrainBuffersToGpu();

    @Override
    public void txoptimizations$build(List<SectionRenderDispatcher.RenderSection.SectionTask> tasks) {
        Thread renderer = Thread.currentThread();

        UrgentWork.forEach(tasks.size(), index -> tasks.get(index).doTask(Thread.currentThread() == renderer ? this.fixedBuffers : TXOPTIMIZATIONS$HELPER_BUFFERS.get()), this::txoptimizations$uploadStaged);
    }

    @Override
    public void txoptimizations$uploadIfFree() {
        long deadline = System.nanoTime() + TXOPTIMIZATIONS$UPLOAD_WAIT_NANOS;

        while (!this.copyLock.tryLock()) {
            if (System.nanoTime() > deadline)
                return;

            Thread.onSpinWait();
        }

        try {
            this.uploadTerrainBuffersToGpu();
        } finally {
            this.copyLock.unlock();
        }
    }

    @Unique
    private void txoptimizations$uploadStaged() {
        this.copyLock.lock();

        try {
            this.uploadTerrainBuffersToGpu();
        } finally {
            this.copyLock.unlock();
        }
    }

    @ModifyExpressionValue(method = "lambda$new$0", at = @At(value = "INVOKE", target = "Lcom/mojang/renderpearl/api/vertex/VertexFormat;getVertexSize()I"), require = 1)
    private int txoptimizations$compactAlignment(int vertexSize, @Local(argsOnly = true) ChunkSectionLayer layer) {
        return CompactTerrain.bufferAlignment(layer, vertexSize);
    }

    @Unique
    private final ConcurrentLinkedQueue<Runnable> txoptimizations$releases = new ConcurrentLinkedQueue<>();

    @Unique
    private final WorkSlice txoptimizations$releaseSlice = new WorkSlice(700_000L);

    @Unique
    private final List<BuiltSection> txoptimizations$built = new ArrayList<>();

    @Override
    public void txoptimizations$add(BuiltSection section) {
        synchronized (this.txoptimizations$built) {
            this.txoptimizations$built.add(section);
        }
    }

    @Override
    public void txoptimizations$resetAll() {
        synchronized (this.txoptimizations$built) {
            for (BuiltSection section : this.txoptimizations$built) {
                section.reset();
                section.txoptimizations$forget();
            }

            this.txoptimizations$built.clear();
        }
    }

    @Override
    public void txoptimizations$cancelAll() {
        synchronized (this.txoptimizations$built) {
            for (BuiltSection section : this.txoptimizations$built)
                section.txoptimizations$cancel();
        }
    }

    @Override
    public void txoptimizations$releaseOnRenderThread(Runnable release) {
        this.txoptimizations$releases.add(release);
    }

    @Redirect(method = "uploadTerrainBuffersToGpu", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/StagingBuffer;startUploading(Lcom/mojang/renderpearl/api/commands/CommandEncoder;)Lcom/mojang/blaze3d/vertex/StagingBuffer$Uploader;"))
    private StagingBuffer.Uploader txoptimizations$releaseBeforeUploading(StagingBuffer stagingBuffer, CommandEncoder encoder) {
        this.txoptimizations$releaseSlice.begin();

        while (!this.txoptimizations$releases.isEmpty() && !this.txoptimizations$releaseSlice.isOver())
            this.txoptimizations$releases.poll().run();

        return stagingBuffer.startUploading(encoder);
    }

    @Shadow
    @Final
    private Map<ChunkSectionLayer, SectionRenderDispatcher.SectionUberBuffers> chunkUberBuffers;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$assignMeshSlots(CallbackInfo ci) {
        if (SectionAllocations.SLOTS != SectionLayers.VALUES.length * 2)
            throw new IllegalStateException("Meshes keep " + SectionAllocations.SLOTS + " allocation slots but " + SectionLayers.VALUES.length + " section layers need " + SectionLayers.VALUES.length * 2);

        this.chunkUberBuffers.forEach((layer, buffers) -> {
            ((UberBufferSlot) buffers.vertexBuffer()).txoptimizations$setSlot(SectionAllocations.vertexSlot(layer));
            ((UberBufferSlot) buffers.indexBuffer()).txoptimizations$setSlot(SectionAllocations.indexSlot(layer));
        });
    }
}
