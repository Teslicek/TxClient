package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DynamicOps;
import com.teslicek.txoptimizations.NbtOpsGrammar;
import net.minecraft.commands.arguments.ResourceOrIdArgument;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.parsing.packrat.commands.CommandParserState;
import net.minecraft.util.parsing.packrat.commands.Grammar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ResourceOrIdArgument.class)
public abstract class ResourceOrIdArgumentGrammarMixin {

    @WrapOperation(method = "createGrammar", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/SnbtGrammar;createParser(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/util/parsing/packrat/commands/Grammar;"), require = 1)
    private static Grammar<CommandParserState, ?> txoptimizations$shareNbtGrammar(DynamicOps<?> ops, Operation<Grammar<CommandParserState, ?>> original) {
        return ops == NbtOps.INSTANCE ? NbtOpsGrammar.shared() : original.call(ops);
    }
}
