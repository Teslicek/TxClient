package com.teslicek.txmods.ui;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.layouts.FrameLayout;
import net.minecraft.client.gui.layouts.GridLayout;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public class ClassicPauseFeedbackScreen extends Screen {

    private static final Component TITLE = Component.translatable("menu.feedback.title");

    private final Screen parent;

    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);

    public ClassicPauseFeedbackScreen(Screen parent) {
        super(TITLE);
        this.parent = parent;
    }

    @Override
    protected void init() {
        layout.addTitleHeader(TITLE, font);

        GridLayout grid = new GridLayout();
        layout.addToContents(grid);

        grid.defaultCellSetting().padding(4, 4, 4, 0);

        GridLayout.RowHelper rows = grid.createRowHelper(2);

        ClassicPauseMenu.addFeedbackButtons(this, rows);

        layout.addToFooter(
            Button.builder(CommonComponents.GUI_BACK, button -> minecraft.gui.setScreen(parent))
                .width(200)
                .build()
        );

        layout.visitWidgets(this::addRenderableWidget);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        layout.arrangeElements();
        FrameLayout.alignInRectangle(layout, 0, 0, width, height, 0.5F, 0.25F);
    }
}
