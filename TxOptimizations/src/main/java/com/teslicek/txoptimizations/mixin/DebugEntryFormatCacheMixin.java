package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.DebugFormatCache;
import java.util.Locale;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = {
    "net.minecraft.client.gui.components.debug.DebugFact",
    "net.minecraft.client.gui.components.debug.DebugEntryFps",
    "net.minecraft.client.gui.components.debug.DebugEntrySectionPosition",
    "net.minecraft.client.gui.components.debug.DebugEntrySystemSpecs",
    "net.minecraft.client.gui.components.debug.DebugEntryTps"
})
public abstract class DebugEntryFormatCacheMixin {

    @Redirect(method = {"formattedValue", "display", "lambda$display$0"}, at = @At(value = "INVOKE", target = "Ljava/lang/String;format(Ljava/util/Locale;Ljava/lang/String;[Ljava/lang/Object;)Ljava/lang/String;"))
    private static String txoptimizations$cachedFormat(Locale locale, String format, Object[] args) {
        return DebugFormatCache.format(locale, format, args);
    }
}
