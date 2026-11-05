package com.teslicek.txmods.modlist;

import java.util.List;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

final class ParentEntry extends ModListEntry {

    private static final Identifier PARENT_TEXTURE = Identifier.fromNamespaceAndPath("txmods", "textures/gui/modlist/parent_mod.png");
    private static final int        BADGE_OUTLINE  = -15698860;
    private static final int        BADGE_FILL     = -16172759;

    private final List<ModInfo> children;

    ParentEntry(ModInfo parent, List<ModInfo> children, ModListWidget list) {
        super(parent, list);
        this.children = children;
    }

    @Override
    public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
        super.extractContent(graphics, mouseX, mouseY, hovered, delta);

        Font      font        = this.client.font;
        int       x           = this.getContentX() - 2;
        int       y           = this.getContentY() + this.yOffset();
        int       shown       = this.list.search(this.list.screen().searchInput(), this.children).size();
        Component count       = Component.literal(shown == this.children.size() ? String.valueOf(shown) : shown + "/" + this.children.size());
        int       countWidth  = font.width(count) - 1;
        int       badgeHeight = 9;
        int       badgeWidth  = Math.max(9, countWidth + 4);
        int       badgeX      = x + ICON_SIZE - badgeWidth;
        int       badgeY      = y + ICON_SIZE - badgeHeight;

        graphics.fill(badgeX + 1, badgeY, badgeX + badgeWidth - 1, badgeY + 1, BADGE_OUTLINE);
        graphics.fill(badgeX, badgeY + 1, badgeX + 1, badgeY + badgeHeight - 1, BADGE_OUTLINE);
        graphics.fill(badgeX + badgeWidth - 1, badgeY + 1, badgeX + badgeWidth, badgeY + badgeHeight - 1, BADGE_OUTLINE);
        graphics.fill(badgeX + 1, badgeY + 1, badgeX + badgeWidth - 1, badgeY + badgeHeight - 1, BADGE_FILL);
        graphics.fill(badgeX + 1, badgeY + badgeHeight - 1, badgeX + badgeWidth - 1, badgeY + badgeHeight, BADGE_OUTLINE);
        graphics.text(font, count.getVisualOrderText(), (int) (badgeX + badgeWidth / 2.0F - countWidth / 2.0F), badgeY + 1, ModListDrawing.BADGE_TEXT, false);

        if (!this.isMouseOver(mouseX, mouseY))
            return;

        boolean hoveringIcon = mouseX >= x - 1 && mouseX <= x - 1 + ICON_SIZE && mouseY >= y - 1 && mouseY <= y - 1 + ICON_SIZE;
        int     u            = this.list.screen().isExpanded(this.mod) ? ICON_SIZE : 0;
        int     v            = hoveringIcon ? ICON_SIZE : 0;

        graphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, HOVER_OVERLAY);
        graphics.blit(RenderPipelines.GUI_TEXTURED, PARENT_TEXTURE, x, y, u, v, ICON_SIZE + u, ICON_SIZE + v, 256, 256, -1);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubleClick) {
        if (click.x() - this.list.getRowLeft() > ICON_SIZE)
            return super.mouseClicked(click, doubleClick);

        this.list.screen().toggleExpanded(this.mod);
        this.list.filter(this.list.screen().searchInput(), false, false);

        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        ModsScreen screen   = this.list.screen();
        boolean    expanded = screen.isExpanded(this.mod);

        if (input.isSelection()) {
            screen.toggleExpanded(this.mod);
            this.list.filter(screen.searchInput(), false, true);

            return true;
        }

        if (input.isLeft()) {
            if (expanded) {
                screen.toggleExpanded(this.mod);
                this.list.filter(screen.searchInput(), false, true);
            }

            return true;
        }

        if (input.isRight()) {
            if (expanded)
                return false;

            screen.toggleExpanded(this.mod);
            this.list.filter(screen.searchInput(), false, true);

            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    boolean quickConfigures() {
        return false;
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return Objects.equals(this.list.entryAt(mouseX, mouseY), this);
    }

    List<ModInfo> children() {
        return this.children;
    }
}
