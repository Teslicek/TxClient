package com.teslicek.txmods.modlist;

import com.teslicek.txmods.TxModsConfig;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

final class ModListWidget extends ObjectSelectionList<ModListEntry> {

    private final ModsScreen        screen;
    private final Set<ModInfo>      added = new HashSet<>();
    private @Nullable List<ModInfo> mods;
    private @Nullable String        selectedModId;
    private @Nullable Double        restoreScroll;

    ModListWidget(Minecraft client, int width, int height, int y, int itemHeight, @Nullable ModListWidget previous, ModsScreen screen) {
        super(client, width, height, y, itemHeight);
        this.screen = screen;

        if (previous == null)
            return;

        this.mods          = previous.mods;
        this.restoreScroll = previous.scrollAmount();
    }

    @Override
    public boolean isFocused() {
        return this.screen.getFocused() == this;
    }

    void select(ModListEntry entry) {
        this.setSelected(entry);
        this.minecraft.getNarrator().saySystemChatQueued(Component.translatable("narrator.select", entry.mod().translatedName()));
    }

    @Override
    public void setSelected(@Nullable ModListEntry entry) {
        super.setSelected(entry);
        this.selectedModId = entry == null ? null : entry.mod().id();
        this.screen.updateSelectedEntry(this.getSelected());
    }

    @Override
    public int addEntry(ModListEntry entry) {
        if (!this.added.add(entry.mod()))
            return 0;

        int index = super.addEntry(entry);

        if (entry.mod().id().equals(this.selectedModId))
            this.setSelected(entry);

        return index;
    }

    @Override
    protected void removeEntry(ModListEntry entry) {
        this.added.remove(entry.mod());
        super.removeEntry(entry);
    }

    @Override
    protected void clearEntries() {
        this.setSelected(null);
        this.added.clear();
        super.clearEntries();
    }

    void finishInit() {
        this.filter(this.screen.searchInput(), true, true);

        if (this.restoreScroll == null)
            return;

        this.setScrollAmount(this.restoreScroll);
        this.restoreScroll = null;
    }

    void reloadFilters() {
        this.filter(this.screen.searchInput(), true, false);
    }

    void filter(String query, boolean refresh, boolean reposition) {
        ModCatalog        catalog   = ModCatalog.get();
        LibraryVisibility libraries = TxModsConfig.modListLibraries();
        ModSorting        sorting   = TxModsConfig.modListSorting();

        this.clearEntries();

        if (this.mods == null || refresh) {
            this.mods = new ArrayList<>(catalog.mods());
            this.mods.sort(sorting.comparator());
        }

        for (ModInfo mod : this.search(query, this.mods)) {
            if (libraries.hides(mod) || catalog.isChild(mod))
                continue;

            if (!catalog.isParent(mod) || !this.hasVisibleChildren(catalog, mod, libraries)) {
                this.addEntry(new ModListEntry(mod, this));

                continue;
            }

            List<ModInfo> children = new ArrayList<>(catalog.children(mod));

            children.sort(sorting.comparator());

            ParentEntry parent = new ParentEntry(mod, children, this);

            this.addEntry(parent);

            if (!this.screen.isExpanded(mod))
                continue;

            List<ModInfo> visible = this.search(query, children).stream().filter(child -> !libraries.hides(child)).toList();

            for (int index = 0; index < visible.size(); index ++)
                this.addEntry(new ChildEntry(visible.get(index), parent, this, index == visible.size() - 1));
        }

        this.placeEntries();

        if (reposition)
            this.reposition();
    }

    List<ModInfo> search(String query, List<ModInfo> candidates) {
        if (query.isEmpty())
            return candidates;

        String lower = query.toLowerCase(Locale.ROOT);

        return candidates.stream()
            .map(mod -> Map.entry(mod, this.matchScore(mod, lower)))
            .filter(match -> match.getValue() > 0)
            .sorted(Comparator.comparingInt((Map.Entry<ModInfo, Integer> match) -> match.getValue()).reversed())
            .map(Map.Entry::getKey)
            .toList();
    }

    void ensureVisible(ModListEntry entry) {
        int top   = this.getRowTop(this.children().indexOf(entry));
        int above = top - this.getY() - 4 - this.defaultEntryHeight;

        if (above < 0)
            this.setScrollAmount(this.scrollAmount() + above);

        int below = this.getBottom() - top - this.defaultEntryHeight * 2;

        if (below < 0)
            this.setScrollAmount(this.scrollAmount() - below);
    }

    @Nullable ModListEntry entryAt(double x, double y) {
        int offset = Mth.floor(y - this.getY()) + (int) this.scrollAmount() - 4;
        int index  = offset / this.defaultEntryHeight;

        if (x >= this.scrollBarX() || x < this.getRowLeft() || x > this.getRowLeft() + this.getRowWidth())
            return null;

        if (index < 0 || offset < 0 || index >= this.getItemCount())
            return null;

        return this.children().get(index);
    }

    int displayedCount(Set<String> ids) {
        int count = 0;

        for (ModListEntry entry : this.children()) {
            if (ids.contains(entry.mod().id()))
                count ++;
        }

        return count;
    }

    ModsScreen screen() {
        return this.screen;
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (input.isUp() || input.isDown())
            return super.keyPressed(input);

        ModListEntry selected = this.getSelected();

        return selected != null && selected.keyPressed(input);
    }

    @Override
    protected void extractListItems(GuiGraphicsExtractor graphics) {
        int entryLeft   = this.getRowLeft();
        int entryWidth  = this.getRowWidth();
        int entryHeight = this.defaultEntryHeight - 4;
        int mouseX      = graphics.mouseX();
        int mouseY      = graphics.mouseY();

        for (int index = 0; index < this.getItemCount(); index ++) {
            int          entryTop    = this.getRowTop(index) + 2;
            int          entryBottom = this.getRowBottom(index);
            ModListEntry entry       = this.children().get(index);

            if (entryBottom < this.getY() || entryTop > this.getBottom())
                continue;

            if (this.isSelectedEntry(entry)) {
                int left  = entryLeft + entry.xOffset() - 2;
                int width = entryWidth - entry.xOffset() + 4;

                graphics.fill(left, entryTop, left + width, entryTop + 2 + entryHeight + 2, this.isFocused() ? -1 : -8355712);
                graphics.fill(left + 1, entryTop + 1, left + width - 1, entryTop + 2 + entryHeight + 1, -16777216);
            }

            entry.setYOffset(2);
            entry.extractContent(graphics, this.isMouseOver(mouseX, mouseY) && Objects.equals(this.entryAt(mouseX, mouseY), entry));
        }
    }

    @Override
    protected int scrollBarX() {
        return this.width - 6;
    }

    @Override
    public int getRowWidth() {
        return this.width - (this.maxScroll() > 0 ? 18 : 12);
    }

    @Override
    public int getRowLeft() {
        return this.getX() + 6;
    }

    @Override
    protected int contentHeight() {
        return super.contentHeight() + 4;
    }

    private int maxScroll() {
        return Math.max(0, this.contentHeight() - (this.getBottom() - this.getY() - 4));
    }

    private boolean isSelectedEntry(ModListEntry entry) {
        ModListEntry selected = this.getSelected();

        return selected != null && selected.mod().id().equals(entry.mod().id());
    }

    private boolean hasVisibleChildren(ModCatalog catalog, ModInfo parent, LibraryVisibility libraries) {
        return !catalog.children(parent).stream().allMatch(libraries::hides);
    }

    private void placeEntries() {
        int rowLeft  = this.getRowLeft();
        int rowWidth = this.getRowWidth();
        int nextY    = this.getY() + 2 - (int) this.scrollAmount();

        for (ModListEntry entry : this.children()) {
            entry.place(rowLeft, rowWidth, nextY);
            nextY += entry.getHeight();
        }
    }

    private void reposition() {
        ModListEntry screenSelected = this.screen.selectedEntry();

        if (screenSelected != null && !this.children().isEmpty()) {
            for (ModListEntry entry : this.children()) {
                if (entry.mod().equals(screenSelected.mod()))
                    this.setSelected(entry);
            }
        }
        else if (this.getSelected() == null && !this.children().isEmpty())
            this.setSelected(this.children().getFirst());

        if (this.scrollAmount() > this.maxScroll())
            this.setScrollAmount(this.maxScroll());
    }

    private int matchScore(ModInfo mod, String query) {
        if (TxModsConfig.modListLibraries().hides(mod))
            return 0;

        if (contains(mod.name(), query) || contains(mod.translatedName(), query) || contains(mod.id(), query))
            return query.length() >= 3 ? 2 : 1;

        if (contains(mod.description(), query) || contains(mod.summary(), query) || mod.authors().stream().anyMatch(author -> contains(author, query)))
            return 1;

        if (termMatches("modmenu.searchTerms.library", query, mod, ModBadge.LIBRARY) || termMatches("modmenu.searchTerms.patchwork", query, mod, ModBadge.PATCHWORK_FORGE) || termMatches("modmenu.searchTerms.deprecated", query, mod, ModBadge.DEPRECATED) || termMatches("modmenu.searchTerms.clientside", query, mod, ModBadge.CLIENT) || I18n.get("modmenu.searchTerms.configurable").contains(query) && mod.hasConfigScreen())
            return 1;

        for (ModInfo child : ModCatalog.get().children(mod)) {
            int score = this.matchScore(child, query);

            if (score > 0)
                return score;
        }

        return 0;
    }

    private static boolean termMatches(String termsKey, String query, ModInfo mod, ModBadge badge) {
        return I18n.get(termsKey).contains(query) && mod.badges().contains(badge);
    }

    private static boolean contains(String text, String query) {
        return text.toLowerCase(Locale.ROOT).contains(query);
    }
}
