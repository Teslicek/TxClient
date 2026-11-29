package com.teslicek.txmods.mixin;

import net.minecraft.client.gui.components.FriendsButton;
import net.minecraft.client.gui.screens.TitleScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TitleScreen.class)
public interface TitleScreenAccountAccess {

    @Accessor("friends")
    @Nullable FriendsButton txmods$getFriends();

    @Invoker("getHorizontalPosition")
    int txmods$getHorizontalPosition(int currentButton, int numberOfButtons, int buttonWidth);
}
