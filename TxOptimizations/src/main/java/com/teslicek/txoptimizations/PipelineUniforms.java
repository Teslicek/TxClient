package com.teslicek.txoptimizations;

public interface PipelineUniforms {

    int NO_SLOT = -1;

    Layout txoptimizations$uniformLayout();

    record Layout(int[] ids, int[] slots, int[] slotById) {

        public int slotOf(int id) {
            return id < this.slotById.length ? this.slotById[id] : NO_SLOT;
        }
    }
}
