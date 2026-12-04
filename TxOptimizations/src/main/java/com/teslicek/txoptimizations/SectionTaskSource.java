package com.teslicek.txoptimizations;

import net.minecraft.client.renderer.chunk.RenderSectionRegion;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection.SectionTask;

public interface SectionTaskSource {

    SectionTask txoptimizations$createTask(RenderSectionRegion region);
}
