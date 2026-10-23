package com.teslicek.txmods.ui;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.TxFullbrightClient;
import com.teslicek.txmods.TxModsClient;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.freecam.Freecam;
import com.teslicek.txmods.offhandplace.OffhandPlaceClicker;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public final class TxModsSettingsScreen extends Screen {

    private static final int BUTTON_WIDTH  = 150;
    private static final int BUTTON_HEIGHT = 20;
    private static final int GAP           = 4;
    private static final int SECTION_GAP   = 10;
    private static final int MAX_COLUMNS   = 4;
    private static final int MARGIN        = 8;

    private static KeyMapping settingsKey;

    private final @Nullable Screen      previous;
    private final Map<Tweak, Boolean>   pending = new EnumMap<>(Tweak.class);
    private int                         minCps;
    private int                         maxCps;

    private TxModsSettingsScreen(@Nullable Screen previous) {
        super(Component.translatable("txmods.settings.title"));
        this.previous = previous;
        this.minCps   = TxModsConfig.offhandPlaceClickerMinCps();
        this.maxCps   = TxModsConfig.offhandPlaceClickerMaxCps();

        for (Tweak tweak : Tweak.values())
            this.pending.put(tweak, TxModsConfig.enabled(tweak));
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
        int columns   = Mth.clamp((this.width - 2 * MARGIN + GAP) / (BUTTON_WIDTH + GAP), 1, MAX_COLUMNS);
        int gridWidth = columns * BUTTON_WIDTH + (columns - 1) * GAP;
        int left      = (this.width - gridWidth) / 2;

        List<AbstractWidget> clicker = List.of(
                this.toggle(Tweak.OFFHAND_PLACE_CLICKER),
                new CpsSlider("txmods.settings.min_cps", this.minCps, value -> this.minCps = value),
                new CpsSlider("txmods.settings.max_cps", this.maxCps, value -> this.maxCps = value)
        );
        List<AbstractWidget> tweaks = new ArrayList<>();

        for (Tweak tweak : Tweak.values()) {
            if (tweak != Tweak.OFFHAND_PLACE_CLICKER)
                tweaks.add(this.toggle(tweak));
        }

        int titleHeight   = this.font.lineHeight + SECTION_GAP;
        int clickerHeight = gridHeight(clicker.size(), columns);
        int tweaksHeight  = gridHeight(tweaks.size(), columns);
        int total         = titleHeight + clickerHeight + SECTION_GAP + tweaksHeight + SECTION_GAP + BUTTON_HEIGHT;
        int top           = Math.max(MARGIN, (this.height - total) / 2);

        int titleWidth = this.font.width(this.title);

        this.addRenderableWidget(new StringWidget((this.width - titleWidth) / 2, top, titleWidth, this.font.lineHeight, this.title, this.font));
        top += titleHeight;
        this.place(clicker, left, top, columns);
        top += clickerHeight + SECTION_GAP;
        this.place(tweaks, left, top, columns);
        top += tweaksHeight + SECTION_GAP;

        int buttonsLeft = (this.width - (2 * BUTTON_WIDTH + GAP)) / 2;

        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.save()).bounds(buttonsLeft, top, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, button -> this.onClose()).bounds(buttonsLeft + BUTTON_WIDTH + GAP, top, BUTTON_WIDTH, BUTTON_HEIGHT).build());
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    private CycleButton<Boolean> toggle(Tweak tweak) {
        CycleButton<Boolean> button = CycleButton.onOffBuilder(this.pending.get(tweak)).create(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT, tweak.label(), (cycle, value) -> this.pending.put(tweak, value));

        button.setTooltip(Tooltip.create(Component.translatable("txmods.tweak." + tweak.id() + ".description")));

        return button;
    }

    private void place(List<AbstractWidget> widgets, int left, int top, int columns) {
        for (int index = 0; index < widgets.size(); index ++) {
            AbstractWidget widget = widgets.get(index);

            widget.setPosition(left + (index % columns) * (BUTTON_WIDTH + GAP), top + (index / columns) * (BUTTON_HEIGHT + GAP));
            this.addRenderableWidget(widget);
        }
    }

    private void save() {
        Minecraft client             = this.minecraft;
        boolean   fullbrightBefore   = TxModsConfig.fullbright();
        boolean   blockOutlineBefore = TxModsConfig.blockOutlines();

        TxModsConfig.applySettings(this.pending, this.minCps, this.maxCps);
        OffhandPlaceClicker.onConfigChanged();

        if (!fullbrightBefore && TxModsConfig.fullbright())
            TxFullbrightClient.requestRefill();

        if (!TxModsConfig.enabled(Tweak.FREECAM))
            Freecam.onSessionEnd(client);

        this.onClose();

        if (blockOutlineBefore != TxModsConfig.blockOutlines())
            client.reloadResourcePacks();
    }

    private static int gridHeight(int count, int columns) {
        int rows = (count + columns - 1) / columns;

        return rows * BUTTON_HEIGHT + (rows - 1) * GAP;
    }

    private static final class CpsSlider extends AbstractSliderButton {

        private static final int RANGE = TxModsConfig.OFFHAND_MAX_CPS - TxModsConfig.OFFHAND_MIN_CPS;

        private final String      label;
        private final IntConsumer target;

        private CpsSlider(String label, int value, IntConsumer target) {
            super(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT, Component.empty(), (double) (value - TxModsConfig.OFFHAND_MIN_CPS) / RANGE);
            this.label  = label;
            this.target = target;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable(this.label, this.cps()));
        }

        @Override
        protected void applyValue() {
            this.target.accept(this.cps());
        }

        private int cps() {
            return TxModsConfig.OFFHAND_MIN_CPS + (int) Math.round(this.value * RANGE);
        }
    }
}
