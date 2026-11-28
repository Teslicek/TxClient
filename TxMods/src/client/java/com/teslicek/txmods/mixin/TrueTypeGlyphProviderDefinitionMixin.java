package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.font.GlyphProvider;
import com.teslicek.txmods.security.FontGuard;
import java.io.IOException;
import net.minecraft.client.gui.font.providers.TrueTypeGlyphProviderDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TrueTypeGlyphProviderDefinition.class)
public abstract class TrueTypeGlyphProviderDefinitionMixin {

    @Inject(method = "load", at = @At("HEAD"))
    private void txmods$blockServerFont(ResourceManager resourceManager, CallbackInfoReturnable<GlyphProvider> info) throws IOException {
        Identifier file = ((TrueTypeGlyphProviderDefinition) (Object) this).location().withPrefix("font/");

        if (FontGuard.blocksServerFont(resourceManager, file))
            throw new IOException("TxMods blocked a TrueType font pushed by a server resource pack: " + file);
    }
}
