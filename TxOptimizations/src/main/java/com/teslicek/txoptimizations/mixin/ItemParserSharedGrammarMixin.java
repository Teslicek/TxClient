package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.serialization.DynamicOps;
import com.teslicek.txoptimizations.NbtOpsGrammar;
import net.minecraft.commands.arguments.item.ItemParser;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.RegistryOps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemParser.class)
public abstract class ItemParserSharedGrammarMixin {

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Lnet/minecraft/nbt/TagParser;create(Lcom/mojang/serialization/DynamicOps;)Lnet/minecraft/nbt/TagParser;"), require = 1)
    private TagParser<Tag> txoptimizations$shareNbtGrammar(DynamicOps<Tag> ops, Operation<TagParser<Tag>> original) {
        if (!(ops instanceof RegistryOps<Tag>))
            throw new IllegalStateException("Item parser ops is not RegistryOps: " + ops.getClass().getName());

        DynamicOps<?> delegate = ((DelegatingOpsAccessor) ops).txoptimizations$delegate();

        if (delegate != NbtOps.INSTANCE)
            throw new IllegalStateException("Item parser RegistryOps does not wrap NbtOps: " + delegate.getClass().getName());

        return TagParserAccessor.txoptimizations$create(ops, NbtOpsGrammar.shared());
    }
}
