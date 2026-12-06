package com.teslicek.txoptimizations.mixin;

import com.mojang.serialization.DynamicOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.parsing.packrat.commands.Grammar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(TagParser.class)
public interface TagParserAccessor {

    @Accessor("grammar")
    Grammar<Tag> txoptimizations$grammar();

    @Accessor("NBT_OPS_PARSER")
    static TagParser<Tag> txoptimizations$nbtOpsParser() {
        throw new AssertionError();
    }

    @Invoker("<init>")
    static TagParser<Tag> txoptimizations$create(DynamicOps<Tag> ops, Grammar<Tag> grammar) {
        throw new AssertionError();
    }
}
