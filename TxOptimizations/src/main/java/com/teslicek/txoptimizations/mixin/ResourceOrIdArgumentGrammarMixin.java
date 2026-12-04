package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DynamicOps;
import net.minecraft.commands.arguments.ResourceOrIdArgument;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.SnbtGrammar;
import net.minecraft.nbt.Tag;
import net.minecraft.util.parsing.packrat.commands.Grammar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ResourceOrIdArgument.class)
public abstract class ResourceOrIdArgumentGrammarMixin {

    @Unique
    private static final Grammar<Tag> TXOPTIMIZATIONS$NBT_GRAMMAR = SnbtGrammar.createParser(NbtOps.INSTANCE);

    @WrapOperation(method = "createGrammar", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/SnbtGrammar;createParser(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/util/parsing/packrat/commands/Grammar;"), require = 1)
    private static Grammar<?> txoptimizations$shareNbtGrammar(DynamicOps<?> ops, Operation<Grammar<?>> original) {
        return ops == NbtOps.INSTANCE ? TXOPTIMIZATIONS$NBT_GRAMMAR : original.call(ops);
    }
}
