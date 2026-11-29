package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.teslicek.txoptimizations.PhaseGroups;
import com.teslicek.txoptimizations.TypedFeatureGroups;
import java.util.Collection;
import java.util.List;
import net.minecraft.client.renderer.feature.FeatureRendererType;
import net.minecraft.client.renderer.feature.phase.FeatureRenderPhase;
import net.minecraft.client.renderer.feature.submit.SubmitNode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.renderer.feature.FeatureRenderDispatcher$PhaseSubmitGrouper")
public abstract class PhaseSubmitGrouperGroupsMixin implements TypedFeatureGroups {

    @Shadow
    @Final
    private List<?> phaseGroups;

    @Shadow
    @Final
    private List<SubmitNode> allSubmits;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$rememberPhaseGroups(CallbackInfo ci, @Local(argsOnly = true) FeatureRenderPhase<?> phase) {
        PhaseGroups.require(phase).txoptimizations$setGroups(this.phaseGroups);
    }

    @Override
    public void txoptimizations$acceptTypedGroup(FeatureRendererType<?> featureType, Collection<? extends SubmitNode> submits, boolean strictlyOrdered) {
        if (submits.isEmpty())
            return;

        int from = this.allSubmits.size();

        this.allSubmits.addAll(submits);
        this.addOrExtendGroup(featureType, strictlyOrdered, from, this.allSubmits.size() - 1);
    }

    @Shadow
    private <Submit extends SubmitNode> void addOrExtendGroup(FeatureRendererType<Submit> featureType, boolean strictlyOrdered, int fromInclusive, int toInclusive) {
        throw new AssertionError();
    }
}
