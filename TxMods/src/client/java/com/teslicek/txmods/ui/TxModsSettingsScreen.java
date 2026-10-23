package com.teslicek.txmods.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxFullbrightClient;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.offhandplace.OffhandPlaceClicker;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public final class TxModsSettingsScreen extends Screen {

    private static final int CELL_WIDTH  = 150;
    private static final int CELL_HEIGHT = 20;
    private static final int GAP         = 4;
    private static final int SECTION_GAP = 10;
    private static final int MAX_COLUMNS = 4;
    private static final int MARGIN      = 8;

    private static KeyMapping settingsKey;

    private final @Nullable Screen previous;

    private TxModsSettingsScreen(@Nullable Screen previous) {
        super(Component.translatable("txmods.settings.title"));
        this.previous = previous;
    }

    public static void register() {
        settingsKey = TxModsClient.key("key.txmods.offhand_place_clicker", InputConstants.UNKNOWN.getValue());
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (settingsKey.consumeClick())
                open(client);
        });
    }

    public static void open(Minecraft client) {
        client.gui.setScreen(new TxModsSettingsScreen(client.gui.screen()));
    }

    @Override
    protected void init() {
        int columns   = Mth.clamp((this.width - 2 * MARGIN + GAP) / (CELL_WIDTH + GAP), 1, MAX_COLUMNS);
        int gridWidth = columns * CELL_WIDTH + (columns - 1) * GAP;
        int left      = (this.width - gridWidth) / 2;

        List<AbstractWidget> clicker = List.of(
                this.checkbox(Tweak.OFFHAND_PLACE_CLICKER),
                new CpsSlider("txmods.settings.min_cps", TxModsConfig.offhandPlaceClickerMinCps(), value -> saveCps(value, TxModsConfig.offhandPlaceClickerMaxCps())),
                new CpsSlider("txmods.settings.max_cps", TxModsConfig.offhandPlaceClickerMaxCps(), value -> saveCps(TxModsConfig.offhandPlaceClickerMinCps(), value))
        );
        List<AbstractWidget> tweaks = new ArrayList<>();

        for (Tweak tweak : Tweak.values()) {
            if (tweak != Tweak.OFFHAND_PLACE_CLICKER)
                tweaks.add(this.checkbox(tweak));
        }

        int titleHeight   = this.font.lineHeight + SECTION_GAP;
        int clickerHeight = gridHeight(clicker.size(), columns);
        int tweaksHeight  = gridHeight(tweaks.size(), columns);
        int total         = titleHeight + clickerHeight + SECTION_GAP + tweaksHeight + SECTION_GAP + CELL_HEIGHT;
        int top           = Math.max(MARGIN, (this.height - total) / 2);
        int titleWidth    = this.font.width(this.title);

        this.addRenderableWidget(new StringWidget((this.width - titleWidth) / 2, top, titleWidth, this.font.lineHeight, this.title, this.font));
        top += titleHeight;
        this.place(clicker, left, top, columns);
        top += clickerHeight + SECTION_GAP;
        this.place(tweaks, left, top, columns);
        top += tweaksHeight + SECTION_GAP;
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds((this.width - CELL_WIDTH) / 2, top, CELL_WIDTH, CELL_HEIGHT).build());
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    private Checkbox checkbox(Tweak tweak) {
        Checkbox checkbox = Checkbox.builder(tweak.label(), this.font)
                .selected(TxModsConfig.enabled(tweak))
                .maxWidth(CELL_WIDTH)
                .onValueChange((box, enabled) -> switchTweak(this.minecraft, tweak, enabled))
                .build();

        checkbox.setTooltip(Tooltip.create(Component.translatable("txmods.tweak." + tweak.id() + ".description")));

        return checkbox;
    }

    private void place(List<AbstractWidget> widgets, int left, int top, int columns) {
        for (int index = 0; index < widgets.size(); index ++) {
            AbstractWidget widget = widgets.get(index);

            widget.setPosition(left + (index % columns) * (CELL_WIDTH + GAP), top + (index / columns) * (CELL_HEIGHT + GAP) + (CELL_HEIGHT - widget.getHeight()) / 2);
            this.addRenderableWidget(widget);
        }
    }

    private static void switchTweak(Minecraft client, Tweak tweak, boolean enabled) {
        boolean fullbrightBefore   = TxModsConfig.fullbright();
        boolean blockOutlineBefore = TxModsConfig.blockOutlines();

        TxModsConfig.setTweak(tweak, enabled);

        if (tweak == Tweak.OFFHAND_PLACE_CLICKER)
            OffhandPlaceClicker.onConfigChanged();

        if (tweak == Tweak.FREECAM && !enabled)
            Freecam.onSessionEnd(client);

        if (!fullbrightBefore && TxModsConfig.fullbright())
            TxFullbrightClient.requestRefill();

        if (blockOutlineBefore != TxModsConfig.blockOutlines())
            client.reloadResourcePacks();
    }

    private static void saveCps(int minCps, int maxCps) {
        TxModsConfig.setOffhandPlaceClickerCps(minCps, maxCps);
        OffhandPlaceClicker.onConfigChanged();
    }

    private static int gridHeight(int count, int columns) {
        int rows = (count + columns - 1) / columns;

        return rows * CELL_HEIGHT + (rows - 1) * GAP;
    }

    private static final class CpsSlider extends AbstractSliderButton {

        private static final int RANGE = TxModsConfig.OFFHAND_MAX_CPS - TxModsConfig.OFFHAND_MIN_CPS;

        private final String      label;
        private final IntConsumer save;
        private int               saved;

        private CpsSlider(String label, int value, IntConsumer save) {
            super(0, 0, CELL_WIDTH, CELL_HEIGHT, Component.empty(), (double) (value - TxModsConfig.OFFHAND_MIN_CPS) / RANGE);
            this.label = label;
            this.save  = save;
            this.saved = value;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable(this.label, this.cps()));
        }

        @Override
        protected void applyValue() {
            int cps = this.cps();

            if (cps == this.saved)
                return;

            this.saved = cps;
            this.save.accept(cps);
        }

        private int cps() {
            return TxModsConfig.OFFHAND_MIN_CPS + (int) Math.round(this.value * RANGE);
        }
    }
}
