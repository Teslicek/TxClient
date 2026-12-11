package com.teslicek.txoptimizations.mixin;

import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.util.parsing.packrat.commands.CommandParserState;
import net.minecraft.util.parsing.packrat.commands.Grammar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TagParser.class)
public interface TagParserAccessor {

    @Accessor("grammar")
    Grammar<CommandParserState, Tag> txoptimizations$grammar();

    @Accessor("NBT_OPS_PARSER")
    static TagParser<Tag> txoptimizations$nbtOpsParser() {
        throw new AssertionError();
    }
}
