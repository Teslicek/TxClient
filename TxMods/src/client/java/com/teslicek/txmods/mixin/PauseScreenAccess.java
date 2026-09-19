package com.teslicek.txmods.mixin;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.server.dialog.Dialog;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(PauseScreen.class)
public interface PauseScreenAccess {

    @Invoker("openScreenButton")
    Button txmods$openScreenButton(Component text, Supplier<Screen> screenSupplier);

    @Invoker("getCustomAdditions")
    Optional<? extends Holder<Dialog>> txmods$getCustomAdditions();
}
