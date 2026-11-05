package com.teslicek.txmods.modlist;

import com.mojang.logging.LogUtils;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ContactInformation;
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

    private final ModContainer        container;
    private final ModMetadata         metadata;
    private final Set<ModBadge>       badges = EnumSet.noneOf(ModBadge.class);
    private final Map<String, String> links  = new HashMap<>();
    private @Nullable String          parent;

    ModInfo(ModContainer container) {
        this.container = container;
        this.metadata  = container.getMetadata();

        String      id      = this.metadata.getId();
        CustomValue modMenu = this.metadata.getCustomValue("modmenu");

        if (modMenu != null && modMenu.getType() == CustomValue.CvType.OBJECT)
            this.readModMenuData(modMenu.getAsObject(), id);

        boolean generated = this.metadata.containsCustomValue("fabric-loom:generated") && this.metadata.getCustomValue("fabric-loom:generated").getAsBoolean();

        if (generated && this.parent == null && container.getContainingMod().isPresent())
            this.parent = container.getContainingMod().get().getMetadata().getId();

        if (id.startsWith("fabric") && this.metadata.containsCustomValue("fabric-api:module-lifecycle")) {
            if (this.parent == null)
                this.parent = "fabric-api";

            this.badges.add(ModBadge.LIBRARY);
        }

        if (id.startsWith("fabric") && isFabricLibrary(this.metadata))
            this.badges.add(ModBadge.LIBRARY);

        if (this.metadata.getEnvironment() == ModEnvironment.CLIENT)
            this.badges.add(ModBadge.CLIENT);

        if (generated || "java".equals(id))
            this.badges.add(ModBadge.LIBRARY);

        if (this.metadata.containsCustomValue("fabric-api:module-lifecycle") && "deprecated".equals(this.metadata.getCustomValue("fabric-api:module-lifecycle").getAsString()))
            this.badges.add(ModBadge.DEPRECATED);

        if (this.metadata.containsCustomValue("patchwork:patcherMeta"))
            this.badges.add(ModBadge.PATCHWORK_FORGE);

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

    public @Nullable ContactInformation contact(String name) {
        for (Person person : this.metadata.getAuthors()) {
            if (person.getName().equals(name))
                return person.getContact();
        }

        for (Person person : this.metadata.getContributors()) {
            if (person.getName().equals(name))
                return person.getContact();
        }

        return null;
    }

    public SortedMap<String, Set<String>> credits() {
        Map<String, Collection<String>> people = new LinkedHashMap<>();

        for (Person contributor : this.metadata.getContributors())
            people.put(contributor.getName(), List.of("Contributor"));

        for (String author : this.authors())
            people.put(author, List.of("Author"));

        SortedMap<String, Set<String>> credits = new TreeMap<>();

        for (Map.Entry<String, Collection<String>> person : people.entrySet()) {
            for (String role : person.getValue())
                credits.computeIfAbsent(role, key -> new LinkedHashSet<>()).add(person.getKey());
        }

        return credits;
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

    public @Nullable String parent() {
        return this.parent;
    }

    public Set<String> licenses() {
        if ("minecraft".equals(this.id()))
            return Set.of("Minecraft EULA");

        return new HashSet<>(this.metadata.getLicense());
    }

    public Map<String, String> links() {
        return this.links;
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

    private void readModMenuData(CustomValue.CvObject modMenu, String id) {
        CustomValue parent = modMenu.get("parent");

        if (parent != null && parent.getType() == CustomValue.CvType.STRING)
            this.parent = parent.getAsString();

        if (parent != null && parent.getType() == CustomValue.CvType.OBJECT)
            this.parent = parentObjectId(parent.getAsObject(), id);

        CustomValue badges = modMenu.get("badges");

        if (badges != null) {
            for (CustomValue badge : badges.getAsArray())
                this.addBadge(badge.getAsString(), id);
        }

        CustomValue links = modMenu.get("links");

        if (links != null) {
            for (Map.Entry<String, CustomValue> link : links.getAsObject())
                this.links.put(link.getKey(), link.getValue().getAsString());
        }
    }

    private void addBadge(String key, String id) {
        ModBadge badge = ModBadge.fromKey(key);

        if (badge == null) {
            LOGGER.warn("Skipping unknown badge key '{}' specified by mod '{}'", key, id);

            return;
        }

        this.badges.add(badge);
    }

    private static @Nullable String parentObjectId(CustomValue.CvObject parent, String id) {
        CustomValue parentId = parent.get("id");

        if (parentId == null) {
            LOGGER.error("Mod {} declares a parent object without an id", id);

            return null;
        }

        if (parentId.getAsString().equals(id)) {
            LOGGER.error("Mod {} declares itself as its own parent", id);

            return null;
        }

        return parentId.getAsString();
    }

    private static boolean isFabricLibrary(ModMetadata metadata) {
        String      id       = metadata.getId();
        Set<String> provides = new HashSet<>(metadata.getProvides());

        return id.equals("fabricloader")
            || id.equals("fabric")
            || id.equals("fabric-api")
            || id.equals("fabric-language-kotlin")
            || provides.contains("fabricloader")
            || provides.contains("fabric")
            || provides.contains("fabric-api");
    }

    private static String translated(String key, String fallback) {
        return Language.getInstance().has(key) ? I18n.get(key) : fallback;
    }
}
