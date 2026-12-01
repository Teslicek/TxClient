package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.BatchSlot;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.feature.phase.SimpleFeatureRenderPhase$FeatureSubmits")
public abstract class FeatureSubmitsBatchSlotMixin {

    @Unique
    private static final AtomicLong GENERATIONS = new AtomicLong();

    @Unique
    private long txoptimizations$generation = GENERATIONS.incrementAndGet();

    @Redirect(method = "add", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"), require = 1)
    private Object txoptimizations$slotBatch(Map<Object, List<?>> batches, Object key, Function<Object, List<?>> create) {
        if (!(key instanceof BatchSlot slot))
            return batches.computeIfAbsent(key, create);

        List<?> batch = slot.txoptimizations$batchFor(this.txoptimizations$generation);

        if (batch != null)
            return batch;

        batch = batches.computeIfAbsent(key, create);
        slot.txoptimizations$setBatch(this.txoptimizations$generation, batch);

        return batch;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void txoptimizations$invalidateSlots(CallbackInfo ci) {
        this.txoptimizations$generation = GENERATIONS.incrementAndGet();
    }
}
