package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.parsing.packrat.commands.TagParseRule;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TagParseRule.class)
public abstract class TagParseRuleSharedParserMixin {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/TagParser;create(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/nbt/TagParser;"), require = 1)
    private TagParser<?> txoptimizations$shareNbtParser(DynamicOps<?> ops, Operation<TagParser<?>> original) {
        return ops == NbtOps.INSTANCE ? TagParserAccessor.txoptimizations$nbtOpsParser() : original.call(ops);
    }
}
