package com.teslicek.txoptimizations;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;

public final class EntityStateReuse {

    private static boolean worldEntity;

    private EntityStateReuse() {
    }

    public static void beginWorldEntity() {
        worldEntity = true;
    }

    public static void endWorldEntity() {
        worldEntity = false;
    }

    public static EntityRenderState stateFor(EntityRenderer<?, ?> renderer, Entity entity) {
        if (!worldEntity)
            return renderer.createRenderState();

        worldEntity = false;

        ReusedEntityState holder = (ReusedEntityState) entity;
        EntityRenderState state  = holder.txoptimizations$reusedState(renderer);

        if (state != null) {
            state.nameTag           = null;
            state.scoreText         = null;
            state.nameTagAttachment = null;

            return state;
        }

        state = renderer.createRenderState();

        if (DisplayCulling.isVanilla(renderer))
            holder.txoptimizations$keepState(renderer, state);

        return state;
    }
}
