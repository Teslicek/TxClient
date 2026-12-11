package com.teslicek.txmods.modlist;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

final class ModIcons {

    private static final Logger                  LOGGER  = LogUtils.getLogger();
    private static final String                  OWN_MOD = "txmods";
    private static final Map<String, Identifier> ICONS   = new HashMap<>();

    private ModIcons() {
    }

    static Identifier icon(ModInfo mod) {
        Identifier cached = ICONS.get(mod.id());

        if (cached != null)
            return cached;

        Minecraft  client   = Minecraft.getInstance();
        Identifier location = Identifier.fromNamespaceAndPath(OWN_MOD, "modlist/" + mod.id() + "_icon");

        client.getTextureManager().registerProvider(location, new ExternalTextureProvider(load(mod, 64 * client.options.guiScale().get())));
        ICONS.put(mod.id(), location);

        return location;
    }

    private static TextureResources load(ModInfo mod, int size) {
        String defaultPath = "assets/" + mod.id() + "/icon.png";

        if ("minecraft".equals(mod.id()))
            return required("assets/" + OWN_MOD + "/modlist/minecraft_icon.png");

        if ("java".equals(mod.id()))
            return required("assets/" + OWN_MOD + "/modlist/java_icon.png");

        String           iconPath = mod.iconPath(size).orElse(defaultPath);
        TextureResources icon     = read(mod.container(), iconPath, !iconPath.equals(defaultPath));

        if (icon != null)
            return icon;

        return required("assets/" + OWN_MOD + "/modlist/unknown_icon.png");
    }

    private static TextureResources required(String path) {
        TextureResources icon = read(ownContainer(), path, true);

        if (icon == null)
            throw new IllegalStateException("TxMods mod list icon " + path + " is missing or broken");

        return icon;
    }

    private static @Nullable TextureResources read(ModContainer source, String iconPath, boolean reportMissing) {
        Path path = source.findPath(iconPath).orElse(null);

        if (path == null) {
            if (reportMissing)
                LOGGER.error("Invalid mod icon for icon source {}: {}", source.getMetadata().getId(), iconPath);

            return null;
        }

        try (InputStream input = Files.newInputStream(path); NativeImage image = NativeImage.read(input)) {
            if (image.getWidth() != image.getHeight()) {
                LOGGER.error("Mod icon must be a square for icon source {}: {}", source.getMetadata().getId(), iconPath);

                return null;
            }

            return TextureResources.from2dImage(() -> OWN_MOD + " mod list icon " + source.getMetadata().getId() + " " + iconPath, image);
        }
        catch (IOException error) {
            LOGGER.error("Invalid mod icon for icon source {}: {}", source.getMetadata().getId(), iconPath, error);

            return null;
        }
    }

    private static ModContainer ownContainer() {
        return FabricLoader.getInstance().getModContainer(OWN_MOD).orElseThrow(() -> new IllegalStateException("The " + OWN_MOD + " mod container is missing"));
    }
}
