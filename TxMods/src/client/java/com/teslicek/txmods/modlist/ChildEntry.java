package com.teslicek.txmods.modlist;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

final class ChildEntry extends ModListEntry {

    private static final int LINE_COLOR = -6250336;

    private final ParentEntry parent;
    private final boolean     bottomChild;

    ChildEntry(ModInfo mod, ParentEntry parent, ModListWidget list, boolean bottomChild) {
        super(mod, list);
        this.parent      = parent;
        this.bottomChild = bottomChild;
    }

    @Override
    public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float delta) {
        super.extractContent(graphics, mouseX, mouseY, hovered, delta);

        int x         = this.getContentX() - 2;
        int y         = this.getContentY() + this.yOffset();
        int rowHeight = this.getContentHeight();

        graphics.fill(x, y - 2, x + 1, y + (this.bottomChild ? rowHeight / 2 : rowHeight + 2), LINE_COLOR);
        graphics.fill(x, y + rowHeight / 2, x + 7, y + rowHeight / 2 + 1, LINE_COLOR);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (!input.isLeft())
            return false;

        this.list.setSelected(this.parent);
        this.list.ensureVisible(this.parent);

        return true;
    }

    @Override
    int xOffset() {
        return 13;
    }
}
