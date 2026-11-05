package com.teslicek.txmods.modlist;

import com.mojang.blaze3d.platform.cursor.CursorTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Util;

class ModListEntry extends ObjectSelectionList.Entry<ModListEntry> {

    static final int ICON_SIZE     = 32;
    static final int HOVER_OVERLAY = -1601138544;

    private static final Identifier CONFIGURATION_TEXTURE = Identifier.fromNamespaceAndPath("txmods", "textures/gui/modlist/mod_configuration.png");
    private static final long       DOUBLE_CLICK_MILLIS   = 250L;

    protected final Minecraft     client;
    protected final ModInfo       mod;
    protected final ModListWidget list;

    private int  yOffset;
    private long lastClick;

    ModListEntry(ModInfo mod, ModListWidget list) {
        this.mod    = mod;
        this.list   = list;
        this.client = Minecraft.getInstance();
    }

    @Override
    public Component getNarration() {
        return Component.literal(this.mod.translatedName());
    }

    @Override
    public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
        int  x        = this.getX() + this.xOffset();
        int  y        = this.getContentY() + this.yOffset;
        int  rowWidth = this.getContentWidth();
        Font font     = this.client.font;

        if ("java".equals(this.mod.id()))
            graphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, ModListDrawing.JAVA_BACKGROUND);

        graphics.blit(RenderPipelines.GUI_TEXTURED, ModIcons.icon(this.mod), x, y, 0.0F, 0.0F, ICON_SIZE, ICON_SIZE, ICON_SIZE, ICON_SIZE, ARGB.white(1.0F));

        Component     name    = Component.literal(this.mod.translatedName());
        FormattedText trimmed = ModListDrawing.trimmed(font, name, rowWidth - ICON_SIZE - 3);

        graphics.text(font, Language.getInstance().getVisualOrder(trimmed), x + ICON_SIZE + 3, y + 1, -1);
        ModListDrawing.badges(graphics, this.mod, x + ICON_SIZE + 3 + font.width(name) + 2, y, x + rowWidth);
        ModListDrawing.wrappedString(graphics, this.mod.summary(), x + ICON_SIZE + 3 + 4, y + 9 + 2, rowWidth - ICON_SIZE - 7, 2, -8355712);

        if (!hovered || !this.quickConfigures())
            return;

        boolean hoveringIcon = mouseX - x < ICON_SIZE;

        graphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, HOVER_OVERLAY);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONFIGURATION_TEXTURE, x, y, 0.0F, hoveringIcon ? ICON_SIZE : 0, ICON_SIZE, ICON_SIZE, 256, 256, ARGB.white(1.0F));

        if (hoveringIcon)
            graphics.requestCursor(CursorTypes.POINTING_HAND);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        long now = Util.getMillis();

        this.list.select(this);

        if (this.mod.hasConfigScreen() && (click.x() - this.list.getRowLeft() <= ICON_SIZE || now - this.lastClick < DOUBLE_CLICK_MILLIS))
            this.list.screen().openConfig(this.mod);

        this.lastClick = now;

        return true;
    }

    boolean quickConfigures() {
        return this.mod.hasConfigScreen();
    }

    ModInfo mod() {
        return this.mod;
    }

    int xOffset() {
        return 0;
    }

    int yOffset() {
        return this.yOffset;
    }

    void setYOffset(int yOffset) {
        this.yOffset = yOffset;
    }

    void place(int x, int width, int y) {
        this.setX(x);
        this.setWidth(width);
        this.setY(y);
    }
}
