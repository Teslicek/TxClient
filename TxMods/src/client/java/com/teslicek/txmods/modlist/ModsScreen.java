package com.teslicek.txmods.modlist;

import com.mojang.blaze3d.Blaze3D;
import com.mojang.logging.LogUtils;
import com.teslicek.txmods.TxModsConfig;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.stream.Collectors;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.CommonLinks;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class ModsScreen extends Screen {

    public static final Component TITLE = Component.translatable("modmenu.title");

    private static final Logger        LOGGER         = LogUtils.getLogger();
    private static final WidgetSprites FILTERS        = new WidgetSprites(Identifier.fromNamespaceAndPath("txmods", "modlist/filters/enabled"), Identifier.fromNamespaceAndPath("txmods", "modlist/filters/disabled"), Identifier.fromNamespaceAndPath("txmods", "modlist/filters/focused"));
    private static final WidgetSprites CONFIGURE      = new WidgetSprites(Identifier.fromNamespaceAndPath("txmods", "modlist/configure/enabled"), Identifier.fromNamespaceAndPath("txmods", "modlist/configure/disabled"), Identifier.fromNamespaceAndPath("txmods", "modlist/configure/focused"));
    private static final Component     CONFIGURE_TEXT = Component.translatable("modmenu.configure");
    private static final Component     TOGGLE_FILTERS = Component.translatable("modmenu.toggleFilterOptions");
    private static final Component     SEARCH         = Component.translatable("modmenu.search");
    private static final Component     WEBSITE        = Component.translatable("modmenu.website");
    private static final Component     ISSUES         = Component.translatable("modmenu.issues");
    private static final Component     SEND_FEEDBACK  = Component.translatable("menu.sendFeedback");
    private static final Component     REPORT_BUGS    = Component.translatable("menu.reportBugs");
    private static final Component     MODS_FOLDER    = Component.translatable("modmenu.modsFolder");
    private static final Component     DROP_INFO_1    = Component.translatable("modmenu.dropInfo.line1");
    private static final Component     DROP_INFO_2    = Component.translatable("modmenu.dropInfo.line2");
    private static final int           PANE_Y         = 67;
    private static final int           RIGHT_PANE_Y   = 48;
    private static final int           GRAY           = -5592406;

    private final Screen      previous;
    private final Set<String> expanded = new HashSet<>();

    private @Nullable ModListEntry          selected;
    private @Nullable ModListWidget         modList;
    private @Nullable DescriptionListWidget description;
    private @Nullable EditBox               searchBox;
    private Button                          sortingButton;
    private Button                          librariesButton;
    private SpriteIconButton                configureButton;
    private Button                          websiteButton;
    private Button                          issuesButton;
    private boolean                         keepFilterOptionsShown;
    private boolean                         filterOptionsShown;
    private int                             paneWidth;
    private int                             rightPaneX;
    private int                             searchBoxX;
    private int                             filtersX;
    private int                             filtersWidth;
    private int                             searchRowWidth;

    public ModsScreen(Screen previous) {
        super(TITLE);
        this.previous = previous;
    }

    @Override
    protected void init() {
        this.paneWidth  = this.width / 2 - 8;
        this.rightPaneX = this.width - this.paneWidth;
        this.modList    = new ModListWidget(this.minecraft, this.paneWidth, this.height - PANE_Y - 36, PANE_Y, 36, this.modList, this);
        this.modList.setX(0);

        int searchBoxWidth = this.paneWidth - 32 - 22;

        this.searchBoxX = this.paneWidth / 2 - searchBoxWidth / 2 - 11;
        this.searchBox  = new EditBox(this.font, this.searchBoxX, 22, searchBoxWidth, 20, this.searchBox, SEARCH);
        this.searchBox.setResponder(text -> this.list().filter(text, false, true));

        Component sortingText    = sortingText();
        Component librariesText  = librariesText();
        int       sortingWidth   = this.font.width(sortingText) + 28;
        int       librariesWidth = this.font.width(librariesText) + 20;

        this.filtersWidth   = librariesWidth + sortingWidth + 2;
        this.searchRowWidth = this.searchBoxX + searchBoxWidth + 22;
        this.updateFiltersX(true);

        SpriteIconButton filtersButton = SpriteIconButton.builder(TOGGLE_FILTERS, button -> this.setFilterOptionsShown(!this.filterOptionsShown), true)
            .size(20, 20)
            .tooltip(TOGGLE_FILTERS)
            .sprite(FILTERS, 20, 20)
            .build();

        filtersButton.setPosition(this.paneWidth / 2 + searchBoxWidth / 2 - 10 + 2, 22);

        this.sortingButton = Button.builder(sortingText, button -> {
            ModSorting[] values = ModSorting.values();

            TxModsConfig.setModListSorting(values[Math.floorMod(TxModsConfig.modListSorting().ordinal() + this.cycleStep(), values.length)]);
            this.list().reloadFilters();
            button.setMessage(sortingText());
        }).pos(this.filtersX, 45).size(sortingWidth, 20).build();

        this.librariesButton = Button.builder(librariesText, button -> {
            LibraryVisibility[] values = LibraryVisibility.values();

            TxModsConfig.setModListLibraries(values[Math.floorMod(TxModsConfig.modListLibraries().ordinal() + this.cycleStep(), values.length)]);
            this.list().reloadFilters();
            button.setMessage(librariesText());
        }).pos(this.filtersX + sortingWidth + 2, 45).size(librariesWidth, 20).build();

        this.configureButton = SpriteIconButton.builder(CONFIGURE_TEXT, button -> this.openConfig(this.selectedMod()), true)
            .size(20, 20)
            .sprite(CONFIGURE, 20, 20)
            .build();
        this.configureButton.setPosition(this.width - 24, RIGHT_PANE_Y);

        int urlButtonWidth = this.paneWidth / 2 - 2;
        int cappedWidth    = Math.min(urlButtonWidth, 200);

        this.websiteButton = Button.builder(WEBSITE, button -> this.openWebsite())
            .pos(this.rightPaneX + urlButtonWidth / 2 - cappedWidth / 2, 84)
            .size(cappedWidth, 20)
            .build();
        this.issuesButton = Button.builder(ISSUES, button -> this.openIssues())
            .pos(this.rightPaneX + urlButtonWidth + 4 + urlButtonWidth / 2 - cappedWidth / 2, 84)
            .size(cappedWidth, 20)
            .build();
        this.description = new DescriptionListWidget(this.minecraft, this.paneWidth, this.height - RIGHT_PANE_Y - 96, 108, 10, this.description, this);
        this.description.setX(this.rightPaneX);

        Button modsFolderButton = Button.builder(MODS_FOLDER, button -> Blaze3D.openUri(modsFolder().toUri()))
            .pos(this.width / 2 - 154, this.height - 28)
            .size(150, 20)
            .build();
        Button doneButton = Button.builder(CommonComponents.GUI_DONE, button -> this.onClose())
            .pos(this.width / 2 + 4, this.height - 28)
            .size(150, 20)
            .build();

        this.modList.finishInit();
        this.setFilterOptionsShown(this.keepFilterOptionsShown && this.filterOptionsShown);
        this.addWidget(this.searchBox);
        this.setInitialFocus(this.searchBox);
        this.addRenderableWidget(filtersButton);
        this.addRenderableWidget(this.sortingButton);
        this.addRenderableWidget(this.librariesButton);
        this.addWidget(this.modList);
        this.addRenderableWidget(this.configureButton);
        this.addRenderableWidget(this.websiteButton);
        this.addRenderableWidget(this.issuesButton);
        this.addWidget(this.description);
        this.addRenderableWidget(modsFolderButton);
        this.addRenderableWidget(doneButton);
        this.keepFilterOptionsShown = true;
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        return super.keyPressed(input) || this.search().keyPressed(input);
    }

    @Override
    public boolean charTyped(CharacterEvent input) {
        return this.search().charTyped(input);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        super.extractRenderState(graphics, mouseX, mouseY, delta);

        ModListEntry  selectedEntry = this.selected;
        ModListWidget list          = this.list();

        if (selectedEntry != null)
            this.descriptions().extractRenderState(graphics, mouseX, mouseY, delta);

        list.extractRenderState(graphics, mouseX, mouseY, delta);
        this.search().extractRenderState(graphics, mouseX, mouseY, delta);
        graphics.centeredText(this.font, this.title, list.getWidth() / 2, 8, -1);
        graphics.centeredText(this.font, DROP_INFO_1, this.width - list.getWidth() / 2, 24 - 9 - 1, GRAY);
        graphics.centeredText(this.font, DROP_INFO_2, this.width - list.getWidth() / 2, 25, GRAY);
        this.extractModCount(graphics, list);

        if (selectedEntry != null)
            this.extractSelectedMod(graphics, selectedEntry.mod(), mouseX, mouseY);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        Path       modsDirectory = FabricLoader.getInstance().getGameDir().resolve("mods");
        List<Path> mods          = paths.stream().filter(ModsScreen::isValidMod).toList();

        if (mods.isEmpty())
            return;

        String names = mods.stream().map(Path::getFileName).map(Path::toString).collect(Collectors.joining(", "));

        this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
            if (confirmed)
                this.copyMods(mods, modsDirectory);

            this.minecraft.gui.setScreen(this);
        }, Component.translatable("modmenu.dropConfirm"), Component.literal(names)));
    }

    @Nullable ModListEntry selectedEntry() {
        return this.selected;
    }

    void updateSelectedEntry(@Nullable ModListEntry entry) {
        if (entry == null)
            return;

        this.selected = entry;

        boolean minecraft = entry.mod().id().equals("minecraft");

        this.descriptions().updateSelectedMod(entry.mod());
        this.configureButton.active  = entry.mod().hasConfigScreen();
        this.configureButton.visible = entry.mod().hasConfigScreen();
        this.configureButton.setTooltip(Tooltip.create(CONFIGURE_TEXT));
        this.websiteButton.setMessage(minecraft ? SEND_FEEDBACK : WEBSITE);
        this.issuesButton.setMessage(minecraft ? REPORT_BUGS : ISSUES);
        this.websiteButton.visible = true;
        this.websiteButton.active  = minecraft || entry.mod().website() != null;
        this.issuesButton.visible  = true;
        this.issuesButton.active   = minecraft || entry.mod().issueTracker() != null;
    }

    void openConfig(ModInfo mod) {
        this.minecraft.gui.setScreen(mod.configScreen(this));
    }

    String searchInput() {
        return this.search().getValue();
    }

    boolean isExpanded(ModInfo mod) {
        return this.expanded.contains(mod.id());
    }

    void toggleExpanded(ModInfo mod) {
        if (!this.expanded.remove(mod.id()))
            this.expanded.add(mod.id());
    }

    private void extractModCount(GuiGraphicsExtractor graphics, ModListWidget list) {
        Component fullModCount = this.modCountText(true, false);

        if (!this.updateFiltersX(false))
            return;

        int available = this.filterOptionsShown ? this.filtersX - 5 : list.getWidth() - 5;

        if (this.font.width(fullModCount) <= available) {
            graphics.text(this.font, fullModCount.getVisualOrderText(), this.searchBoxX, 52, -1, true);

            return;
        }

        graphics.text(this.font, this.modCountText(false, false).getVisualOrderText(), this.searchBoxX, 46, -1, true);
        graphics.text(this.font, this.libraryCountText(false).getVisualOrderText(), this.searchBoxX, 57, -1, true);
    }

    private void extractSelectedMod(GuiGraphicsExtractor graphics, ModInfo mod, int mouseX, int mouseY) {
        int x           = this.rightPaneX;
        int imageOffset = 36;
        int lineSpacing = 10;

        if ("java".equals(mod.id()))
            graphics.fill(x, RIGHT_PANE_Y, x + 32, RIGHT_PANE_Y + 32, ModListDrawing.JAVA_BACKGROUND);

        graphics.blit(RenderPipelines.GUI_TEXTURED, ModIcons.icon(mod), x, RIGHT_PANE_Y, 0.0F, 0.0F, 32, 32, 32, 32, -1);

        FormattedText trimmedName = ModListDrawing.trimmed(this.font, Component.literal(mod.translatedName()), this.width - (x + imageOffset));
        int           nameWidth   = this.font.width(trimmedName);

        graphics.text(this.font, Language.getInstance().getVisualOrder(trimmedName), x + imageOffset, 49, -1, true);

        if (mouseX > x + imageOffset && mouseY > 49 && mouseY < 49 + 9 && mouseX < x + imageOffset + nameWidth)
            graphics.setTooltipForNextFrame(Component.translatable("modmenu.modIdToolTip", mod.id()), mouseX, mouseY);

        ModListDrawing.badges(graphics, mod, x + imageOffset + nameWidth + 2, RIGHT_PANE_Y, this.width - 28);
        graphics.text(this.font, mod.prefixedVersion(), x + imageOffset, 50 + lineSpacing, GRAY, true);

        List<String> authors = mod.authors();

        if (!authors.isEmpty())
            ModListDrawing.wrappedString(graphics, I18n.get("modmenu.authorPrefix", String.join(", ", authors)), x + imageOffset, 50 + lineSpacing * 2, this.paneWidth - imageOffset - 4, 1, GRAY);
    }

    private Component modCountText(boolean includeLibraries, boolean onInit) {
        int[] rootMods = this.formatModCount(this.rootIds(false), onInit);

        if (!includeLibraries || onInit)
            return ModListDrawing.numeric("modmenu.showingMods", rootMods);

        int[] rootLibraries = this.formatModCount(this.rootIds(true), false);

        if (rootLibraries.length == 1 && rootLibraries[0] != 0 || rootLibraries.length == 2 && rootLibraries[1] != 0)
            return ModListDrawing.numeric("modmenu.showingModsLibraries", rootMods, rootLibraries);

        return ModListDrawing.numeric("modmenu.showingMods", rootMods);
    }

    private Component libraryCountText(boolean onInit) {
        if (onInit)
            return Component.empty();

        return ModListDrawing.numeric("modmenu.showingLibraries", this.formatModCount(this.rootIds(true), false));
    }

    private Set<String> rootIds(boolean libraries) {
        LibraryVisibility visibility = TxModsConfig.modListLibraries();

        return ModCatalog.get().roots().stream()
            .filter(mod -> mod.badges().contains(ModBadge.LIBRARY) == libraries)
            .filter(mod -> !libraries || !visibility.hides(mod))
            .map(ModInfo::id)
            .collect(Collectors.toSet());
    }

    private int[] formatModCount(Set<String> ids, boolean allVisible) {
        int visible = this.list().displayedCount(ids);
        int total   = ids.size();

        return visible != total && !allVisible ? new int[] {visible, total} : new int[] {total};
    }

    private boolean updateFiltersX(boolean onInit) {
        boolean fullTooWide      = this.filtersWidth + this.font.width(this.modCountText(true, onInit)) + 20 >= this.searchRowWidth;
        boolean modsTooWide      = this.filtersWidth + this.font.width(this.modCountText(false, onInit)) + 20 >= this.searchRowWidth;
        boolean librariesTooWide = this.filtersWidth + this.font.width(this.libraryCountText(onInit)) + 20 >= this.searchRowWidth;

        if (fullTooWide && (modsTooWide || librariesTooWide)) {
            this.filtersX = this.paneWidth / 2 - this.filtersWidth / 2;

            return !this.filterOptionsShown;
        }

        this.filtersX = this.searchRowWidth - this.filtersWidth + 1;

        return true;
    }

    private void setFilterOptionsShown(boolean shown) {
        this.filterOptionsShown      = shown;
        this.sortingButton.visible   = shown;
        this.librariesButton.visible = shown;
    }

    private int cycleStep() {
        return this.minecraft.hasShiftDown() ? -1 : 1;
    }

    private void openWebsite() {
        ModInfo mod = this.selectedMod();

        if (mod.id().equals("minecraft")) {
            ConfirmLinkScreen.confirmLinkNow(this, SharedConstants.getCurrentVersion().stable() ? CommonLinks.RELEASE_FEEDBACK : CommonLinks.SNAPSHOT_FEEDBACK, true);

            return;
        }

        String website = mod.website();

        if (website != null)
            ConfirmLinkScreen.confirmLinkNow(this, URI.create(website), false);
    }

    private void openIssues() {
        ModInfo mod = this.selectedMod();

        if (mod.id().equals("minecraft")) {
            ConfirmLinkScreen.confirmLinkNow(this, CommonLinks.SNAPSHOT_BUGS_FEEDBACK, true);

            return;
        }

        String issues = mod.issueTracker();

        if (issues != null)
            ConfirmLinkScreen.confirmLinkNow(this, URI.create(issues), false);
    }

    private void copyMods(List<Path> mods, Path modsDirectory) {
        for (Path path : mods) {
            try {
                Files.copy(path, modsDirectory.resolve(path.getFileName()));
            }
            catch (IOException error) {
                LOGGER.warn("Failed to copy mod from {} to {}", path, modsDirectory.resolve(path.getFileName()), error);
                SystemToast.onPackCopyFailure(this.minecraft, path.toString());

                return;
            }
        }

        SystemToast.add(this.minecraft.gui.toastManager(), SystemToast.SystemToastId.PERIODIC_NOTIFICATION, Component.translatable("modmenu.dropSuccessful.line1"), Component.translatable("modmenu.dropSuccessful.line2"));
    }

    private ModInfo selectedMod() {
        if (this.selected == null)
            throw new IllegalStateException("A mod list button was pressed with no mod selected");

        return this.selected.mod();
    }

    private ModListWidget list() {
        if (this.modList == null)
            throw new IllegalStateException("The mod list is used before the mods screen was initialized");

        return this.modList;
    }

    private DescriptionListWidget descriptions() {
        if (this.description == null)
            throw new IllegalStateException("The mod description is used before the mods screen was initialized");

        return this.description;
    }

    private EditBox search() {
        if (this.searchBox == null)
            throw new IllegalStateException("The mod search box is used before the mods screen was initialized");

        return this.searchBox;
    }

    private static Component sortingText() {
        return CommonComponents.optionNameValue(Component.translatable("option.modmenu.sorting"), Component.translatable("option.modmenu.sorting." + TxModsConfig.modListSorting().name().toLowerCase(Locale.ROOT)));
    }

    private static Component librariesText() {
        return CommonComponents.optionNameValue(Component.translatable("option.modmenu.show_libraries"), Component.translatable("option.modmenu.show_libraries." + TxModsConfig.modListLibraries().name().toLowerCase(Locale.ROOT)));
    }

    private static boolean isValidMod(Path mod) {
        try (JarFile jar = new JarFile(mod.toFile())) {
            return jar.getEntry("fabric.mod.json") != null;
        }
        catch (IOException error) {
            return false;
        }
    }

    private static Path modsFolder() {
        ModContainer container = FabricLoader.getInstance().getModContainer("txmods").orElseThrow(() -> new IllegalStateException("The txmods mod container is missing"));

        while (container.getContainingMod().isPresent())
            container = container.getContainingMod().get();

        if (container.getOrigin().getKind() == ModOrigin.Kind.PATH)
            return container.getOrigin().getPaths().getFirst().getParent();

        return FabricLoader.getInstance().getGameDir().resolve("mods");
    }
}
