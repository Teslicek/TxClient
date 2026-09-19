package com.teslicek.txmods.mixin;

import net.minecraft.client.gui.Hud;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Hud.class)
public interface HudTitleAccessor {

    @Accessor("title")
    @Nullable Component txmods$getTitle();

    @Accessor("subtitle")
    @Nullable Component txmods$getSubtitle();

    @Accessor("titleTime")
    int txmods$getTitleTime();
}
