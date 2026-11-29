package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.frontend.FrontendRenderPipeline;
import com.teslicek.txoptimizations.PipelinePassStamp;
import com.teslicek.txoptimizations.PipelineUniforms;
import com.teslicek.txoptimizations.UniformIds;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntMaps;
import java.util.Arrays;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(FrontendRenderPipeline.class)
public abstract class FrontendRenderPipelineMixin implements PipelinePassStamp, PipelineUniforms {

    @Unique
    private long txoptimizations$validatedPass;

    @Override
    public long txoptimizations$getValidatedPass() {
        return this.txoptimizations$validatedPass;
    }

    @Override
    public void txoptimizations$setValidatedPass(long pass) {
        this.txoptimizations$validatedPass = pass;
    }

    @Shadow
    @Final
    private Object2IntMap<String> uniformIndices;

    @Unique
    private Layout txoptimizations$layout;

    @Override
    public Layout txoptimizations$uniformLayout() {
        Layout layout = this.txoptimizations$layout;

        if (layout == null) {
            layout                      = this.txoptimizations$flatten();
            this.txoptimizations$layout = layout;
        }

        return layout;
    }

    @Unique
    private Layout txoptimizations$flatten() {
        Object2IntMap<String> map     = ((UnmodifiableObject2IntMapAccessor) this.uniformIndices).txoptimizations$map();
        int[]                 ids     = new int[map.size()];
        int[]                 slots   = new int[map.size()];
        int                   index   = 0;
        int                   largest = -1;

        for (Object2IntMap.Entry<String> uniform : Object2IntMaps.fastIterable(map)) {
            ids[index]   = UniformIds.id(uniform.getKey());
            slots[index] = uniform.getIntValue();
            largest      = Math.max(largest, ids[index]);
            index ++;
        }

        int[] slotById = new int[largest + 1];

        Arrays.fill(slotById, NO_SLOT);

        for (int uniform = 0; uniform < ids.length; uniform ++) {
            if (slotById[ids[uniform]] != NO_SLOT)
                throw new IllegalStateException("Pipeline uniform id " + ids[uniform] + " appears twice");

            slotById[ids[uniform]] = slots[uniform];
        }

        return new Layout(ids, slots, slotById);
    }
}
