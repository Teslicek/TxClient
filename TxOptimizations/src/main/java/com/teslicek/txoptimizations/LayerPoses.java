package com.teslicek.txoptimizations;

import java.util.Set;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.animal.equine.BabyDonkeyModel;
import net.minecraft.client.renderer.entity.layers.EnderEyesLayer;
import net.minecraft.client.renderer.entity.layers.HorseMarkingLayer;
import net.minecraft.client.renderer.entity.layers.IronGolemCrackinessLayer;
import net.minecraft.client.renderer.entity.layers.PhantomEyesLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.layers.SpiderEyesLayer;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.client.renderer.entity.layers.WolfCollarLayer;
import org.jspecify.annotations.Nullable;

public final class LayerPoses {

    private static final Set<Class<?>> SUBMIT_ONLY = Set.of(VillagerProfessionLayer.class, HorseMarkingLayer.class, IronGolemCrackinessLayer.class, WolfCollarLayer.class, EnderEyesLayer.class, PhantomEyesLayer.class, SpiderEyesLayer.class);

    private static @Nullable Model<Object> pending;
    private static @Nullable Object        pendingState;

    private LayerPoses() {
    }

    public static boolean canDefer(Model<?> model) {
        return ((ModelTwin) model).txoptimizations$isCopy() && !(model instanceof BabyDonkeyModel);
    }

    public static void defer(Model<Object> model, Object state) {
        if (pending != null)
            throw new IllegalStateException("The layer pose of " + pending.getClass().getName() + " is still deferred while " + model.getClass().getName() + " submits");

        pending      = model;
        pendingState = state;
    }

    public static void poseFor(RenderLayer<?, ?> layer, Model<?> parent) {
        Model<Object> model = pending;

        if (model == null || parent != model || !RenderThreadStack.isMain() || SUBMIT_ONLY.contains(layer.getClass()))
            return;

        Object state = pendingState;

        pending      = null;
        pendingState = null;
        model.setupAnim(state);
    }

    public static void finish() {
        if (pending == null || !RenderThreadStack.isMain())
            return;

        pending      = null;
        pendingState = null;
    }
}
