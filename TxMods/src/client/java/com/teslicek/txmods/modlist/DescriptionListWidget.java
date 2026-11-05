package com.teslicek.txmods.modlist;

import com.mojang.blaze3d.Blaze3D;
import java.net.URI;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.loader.api.metadata.ContactInformation;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

final class DescriptionListWidget extends AbstractSelectionList<DescriptionListWidget.DescriptionEntry> {

    private static final Component LINKS_TEXT        = Component.translatable("modmenu.links");
    private static final Component SOURCE_TEXT       = Component.translatable("modmenu.source").withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.UNDERLINE);
    private static final Component LICENSE_TEXT      = Component.translatable("modmenu.license");
    private static final Component VIEW_CREDITS_TEXT = Component.translatable("modmenu.viewCredits").withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.UNDERLINE);
    private static final Component CREDITS_TEXT      = Component.translatable("modmenu.credits");
    private static final int       TEXT_COLOR        = -5592406;

    private final ModsScreen  screen;
    private final Font        font;
    private @Nullable ModInfo selectedMod;

    DescriptionListWidget(Minecraft client, int width, int height, int y, int itemHeight, @Nullable DescriptionListWidget previous, ModsScreen screen) {
        super(client, width, height, y, itemHeight);
        this.screen = screen;
        this.font   = client.font;

        if (previous != null && previous.selectedMod != null) {
            this.updateSelectedMod(previous.selectedMod);
            this.setScrollAmount(previous.scrollAmount());
        }

        ModListEntry selected = screen.selectedEntry();

        if (selected != null)
            this.updateSelectedMod(selected.mod());
    }

    @Override
    public @Nullable DescriptionEntry getSelected() {
        return null;
    }

    @Override
    public int getRowWidth() {
        return this.width - 10;
    }

    @Override
    protected int scrollBarX() {
        return this.width - 6 + this.getX();
    }

    @Override
    public void updateWidgetNarration(NarrationElementOutput output) {
        if (this.selectedMod != null)
            output.add(NarratedElementType.TITLE, this.selectedMod.translatedName() + " " + this.selectedMod.prefixedVersion());
    }

    void updateSelectedMod(ModInfo mod) {
        this.selectedMod = mod;
        this.clearEntries();
        this.setScrollAmount(-Double.MAX_VALUE);
        this.rebuild(mod);
    }

    @Override
    protected void extractListItems(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        this.enableScissor(graphics);
        super.extractListItems(graphics, mouseX, mouseY, delta);
        graphics.disableScissor();
    }

    private void rebuild(ModInfo mod) {
        int       wrapWidth   = this.getRowWidth() - 5;
        Component description = Component.literal(mod.translatedDescription());

        if (!description.getString().isEmpty())
            this.addLines(description, wrapWidth, 0);

        Map<String, String> links  = mod.links();
        String              source = mod.source();

        if (!links.isEmpty() || source != null) {
            this.addEmpty();
            this.addLines(LINKS_TEXT, wrapWidth, 0);

            if (source != null)
                this.addLinkLines(SOURCE_TEXT, source, wrapWidth - 16);

            for (Map.Entry<String, String> link : links.entrySet())
                this.addLinkLines(Component.translatable(link.getKey()).withStyle(ChatFormatting.BLUE).withStyle(ChatFormatting.UNDERLINE), link.getValue(), wrapWidth - 16);
        }

        Set<String> licenses = mod.licenses();

        if (!licenses.isEmpty()) {
            this.addEmpty();
            this.addLines(LICENSE_TEXT, wrapWidth, 0);

            for (String license : licenses)
                this.addIndentedLines(Component.literal(license), wrapWidth - 16, 8);
        }

        if ("minecraft".equals(mod.id())) {
            this.addEmpty();

            for (FormattedCharSequence line : this.font.split(VIEW_CREDITS_TEXT, wrapWidth))
                this.addEntry(new CreditsEntry(line));

            return;
        }

        if ("java".equals(mod.id()))
            return;

        Map<String, Set<String>> credits = mod.credits();

        if (credits.isEmpty())
            return;

        this.addEmpty();
        this.addLines(CREDITS_TEXT, wrapWidth, 0);

        Iterator<Map.Entry<String, Set<String>>> roles = credits.entrySet().iterator();

        while (roles.hasNext()) {
            Map.Entry<String, Set<String>> role = roles.next();

            this.addIndentedLines(roleText(role.getKey()), wrapWidth - 16, 8);

            for (String contributor : role.getValue())
                this.addContributorLines(mod, contributor, wrapWidth - 24);

            if (roles.hasNext())
                this.addEmpty();
        }
    }

    private void addEmpty() {
        this.addEntry(new DescriptionEntry(FormattedCharSequence.EMPTY, 0));
    }

    private void addLines(Component text, int wrapWidth, int indent) {
        for (FormattedCharSequence line : this.font.split(text, wrapWidth))
            this.addEntry(new DescriptionEntry(line, indent));
    }

    private void addIndentedLines(Component text, int wrapWidth, int firstIndent) {
        int indent = firstIndent;

        for (FormattedCharSequence line : this.font.split(text, wrapWidth)) {
            this.addEntry(new DescriptionEntry(line, indent));
            indent = firstIndent + 8;
        }
    }

    private void addLinkLines(Component text, String link, int wrapWidth) {
        int indent = 8;

        for (FormattedCharSequence line : this.font.split(text, wrapWidth)) {
            this.addEntry(new LinkEntry(line, URI.create(link), indent));
            indent = 16;
        }
    }

    private void addContributorLines(ModInfo mod, String contributor, int wrapWidth) {
        ContactInformation contact = mod.contact(contributor);
        String             email   = contact == null ? null : contact.get("email").orElse(null);
        int                indent  = 16;

        for (FormattedCharSequence line : this.font.split(Component.literal(contributor), wrapWidth)) {
            this.addEntry(email == null ? new DescriptionEntry(line, indent) : new MailEntry(line, email, indent));
            indent = 24;
        }
    }

    private static Component roleText(String roleName) {
        String translationKey = roleName.replaceAll("[ -]", "_").toLowerCase();
        String fallback       = roleName.endsWith("r") ? roleName + "s" : roleName;

        return Component.translatableWithFallback("modmenu.credits.role." + translationKey, fallback).append(Component.literal(":"));
    }

    class DescriptionEntry extends ContainerObjectSelectionList.Entry<DescriptionEntry> {

        protected final FormattedCharSequence text;
        protected final int                   indent;

        DescriptionEntry(FormattedCharSequence text, int indent) {
            this.text   = text;
            this.indent = indent;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            graphics.text(DescriptionListWidget.this.font, this.text, this.getX() + this.indent, this.getContentY(), TEXT_COLOR);
        }

        @Override
        public boolean isMouseOver(double mouseX, double mouseY) {
            if (!super.isMouseOver(mouseX, mouseY))
                return false;

            double relativeX = mouseX - DescriptionListWidget.this.getRowLeft() - this.indent;

            return relativeX >= 0.0 && relativeX < DescriptionListWidget.this.font.width(this.text);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }

        protected void confirmOpen(URI uri) {
            Minecraft client = DescriptionListWidget.this.minecraft;

            client.gui.setScreen(new ConfirmLinkScreen(open -> {
                if (open)
                    Blaze3D.openUri(uri);

                client.gui.setScreen(DescriptionListWidget.this.screen);
            }, uri, false));
        }
    }

    final class LinkEntry extends DescriptionEntry {

        private final URI link;

        LinkEntry(FormattedCharSequence text, URI link, int indent) {
            super(text, indent);
            this.link = link;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
            if (this.isMouseOver(click.x(), click.y()))
                this.confirmOpen(this.link);

            return super.mouseClicked(click, doubleClick);
        }
    }

    final class MailEntry extends DescriptionEntry {

        private final String email;

        MailEntry(FormattedCharSequence text, String email, int indent) {
            super(text, indent);
            this.email = email;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
            super.extractContent(graphics, mouseX, mouseY, hovered, delta);
            graphics.text(DescriptionListWidget.this.font, Component.literal(" ").append(Component.literal("✉")), this.getContentX() + this.indent + DescriptionListWidget.this.font.width(this.text) + 1, this.getContentY(), TEXT_COLOR);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
            if (this.isMouseOver(click.x(), click.y()))
                this.confirmOpen(URI.create("mailto:" + this.email));

            return super.mouseClicked(click, doubleClick);
        }
    }

    final class CreditsEntry extends DescriptionEntry {

        CreditsEntry(FormattedCharSequence text) {
            super(text, 0);
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
            if (this.isMouseOver(click.x(), click.y()))
                DescriptionListWidget.this.minecraft.gui.setScreen(new CreditsAndAttributionScreen(DescriptionListWidget.this.screen));

            return super.mouseClicked(click, doubleClick);
        }
    }
}
