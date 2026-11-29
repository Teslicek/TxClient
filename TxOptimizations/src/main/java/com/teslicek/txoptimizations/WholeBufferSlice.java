package com.teslicek.txoptimizations;

import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;

public record WholeBufferSlice(GpuBuffer buffer, GpuBufferSlice slice) {
}
