package com.teslicek.txmods.modlist;

import com.mojang.logging.LogUtils;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.CustomValue;
import net.fabricmc.loader.api.metadata.ModEnvironment;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class ModInfo {

    private static final Logger       LOGGER           = LogUtils.getLogger();
    private static final List<String> VERSION_PREFIXES = List.of("version", "ver", "v");

    private final ModContainer  container;
    private final ModMetadata   metadata;
    private final Set<ModBadge> badges = EnumSet.noneOf(ModBadge.class);

    ModInfo(ModContainer container) {
        this.container = container;
        this.metadata  = container.getMetadata();

        String id = this.metadata.getId();

        this.readDeclaredBadges(id);

        if ("fabricloader".equals(id) || "java".equals(id))
            this.badges.add(ModBadge.LIBRARY);

        if (this.metadata.getEnvironment() == ModEnvironment.CLIENT)
            this.badges.add(ModBadge.CLIENT);

        if ("minecraft".equals(id))
            this.badges.add(ModBadge.MINECRAFT);
    }

    public String id() {
        return this.metadata.getId();
    }

    public String name() {
        return this.metadata.getName();
    }

    public ModContainer container() {
        return this.container;
    }

    public String translatedName() {
        return translated("modmenu.nameTranslation." + this.id(), this.name());
    }

    public String description() {
        return this.metadata.getDescription();
    }

    public String translatedDescription() {
        String description = translated("modmenu.descriptionTranslation." + this.id(), this.description());

        if ("java".equals(this.id()))
            return description + "\n" + I18n.get("modmenu.javaDistributionName", this.name());

        return description;
    }

    public String summary() {
        return translated("modmenu.summaryTranslation." + this.id(), this.translatedDescription());
    }

    public String version() {
        return "java".equals(this.id()) ? System.getProperty("java.version") : this.metadata.getVersion().getFriendlyString();
    }

    public String prefixedVersion() {
        String version = this.version().trim();

        for (String prefix : VERSION_PREFIXES) {
            if (version.startsWith(prefix))
                return "v" + version.substring(prefix.length());
        }

        return "v" + version;
    }

    public List<String> authors() {
        List<String> authors = this.metadata.getAuthors().stream().map(Person::getName).toList();

        if (!authors.isEmpty())
            return authors;

        if ("minecraft".equals(this.id()))
            return List.of("Mojang Studios");

        if ("java".equals(this.id()))
            return List.of(System.getProperty("java.vendor"));

        return authors;
    }

    public Set<ModBadge> badges() {
        return this.badges;
    }

    public @Nullable String website() {
        if ("minecraft".equals(this.id()))
            return "https://www.minecraft.net/";

        if ("java".equals(this.id()))
            return System.getProperty("java.vendor.url");

        return this.metadata.getContact().get("homepage").orElse(null);
    }

    public @Nullable String issueTracker() {
        return this.metadata.getContact().get("issues").orElse(null);
    }

    public @Nullable String source() {
        return this.metadata.getContact().get("sources").orElse(null);
    }

    public Set<String> licenses() {
        if ("minecraft".equals(this.id()))
            return Set.of("Minecraft EULA");

        return new HashSet<>(this.metadata.getLicense());
    }

    public boolean hasConfigScreen() {
        return "minecraft".equals(this.id());
    }

    public Screen configScreen(Screen parent) {
        if (!this.hasConfigScreen())
            throw new IllegalStateException("Mod " + this.id() + " has no config screen");

        return new OptionsScreen(parent, Minecraft.getInstance().options);
    }

    public Optional<String> iconPath(int size) {
        return this.metadata.getIconPath(size);
    }

    private void readDeclaredBadges(String id) {
        CustomValue modMenu = this.metadata.getCustomValue("modmenu");

        if (modMenu == null || modMenu.getType() != CustomValue.CvType.OBJECT)
            return;

        CustomValue badges = modMenu.getAsObject().get("badges");

        if (badges == null)
            return;

        for (CustomValue badge : badges.getAsArray()) {
            if (!"library".equals(badge.getAsString())) {
                LOGGER.warn("Skipping unknown badge key '{}' specified by mod '{}'", badge.getAsString(), id);

                continue;
            }

            this.badges.add(ModBadge.LIBRARY);
        }
    }

    private static String translated(String key, String fallback) {
        return Language.getInstance().has(key) ? I18n.get(key) : fallback;
    }
}
