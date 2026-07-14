package com.teslicek.txmods.renderopt;

import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.player.PlayerModelType;
import org.jetbrains.annotations.Nullable;

public final class PlayerWideSlimRendererHolder {

    public static @Nullable EntityRenderer<?, ?> WIDE_RENDERER;
    public static @Nullable EntityRenderer<?, ?> SLIM_RENDERER;

    private PlayerWideSlimRendererHolder() {

    }

    public static @Nullable EntityRenderer<?, ?> forModel(PlayerModelType model) {

        if (model == PlayerModelType.WIDE)
            return WIDE_RENDERER;

        if (model == PlayerModelType.SLIM)
            return SLIM_RENDERER;

        return null;
    }
}
