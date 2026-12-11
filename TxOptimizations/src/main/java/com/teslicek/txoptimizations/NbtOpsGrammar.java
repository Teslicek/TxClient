package com.teslicek.txoptimizations;

import com.teslicek.txoptimizations.mixin.TagParserAccessor;
import net.minecraft.nbt.Tag;
import net.minecraft.util.parsing.packrat.commands.CommandParserState;
import net.minecraft.util.parsing.packrat.commands.Grammar;

public final class NbtOpsGrammar {

    private NbtOpsGrammar() {
    }

    public static Grammar<CommandParserState, Tag> shared() {
        return ((TagParserAccessor) TagParserAccessor.txoptimizations$nbtOpsParser()).txoptimizations$grammar();
    }
}
