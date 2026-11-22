package com.teslicek.txoptimizations;

import net.minecraft.ChatFormatting;
import org.jspecify.annotations.Nullable;

public final class ChatFormattingCodes {

    private static final int              ASCII    = 128;
    private static final ChatFormatting[] BY_ASCII = byAscii();

    private ChatFormattingCodes() {
    }

    public static @Nullable ChatFormatting byCode(char code) {
        char lower = Character.toLowerCase(code);

        return lower < ASCII ? BY_ASCII[lower] : null;
    }

    private static ChatFormatting[] byAscii() {
        ChatFormatting[] formats = ChatFormatting.values();
        ChatFormatting[] table   = new ChatFormatting[ASCII];

        for (int index = formats.length - 1; index >= 0; index --) {
            char code = ((ChatFormattingCode) (Object) formats[index]).txoptimizations$code();

            if (code >= ASCII)
                throw new IllegalStateException("Chat formatting " + formats[index] + " uses non-ASCII code " + (int) code);

            table[code] = formats[index];
        }

        return table;
    }
}
