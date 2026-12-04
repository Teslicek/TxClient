package com.teslicek.txoptimizations;

import java.util.List;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection.SectionTask;

public interface SectionBatches {

    void txoptimizations$build(List<SectionTask> tasks);

    void txoptimizations$uploadIfFree();
}
