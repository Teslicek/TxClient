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
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.layouts.LinearLayout;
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
    }

    public static void onEndClientTick(Minecraft client) {
        while (settingsKey.consumeClick())
            open(client);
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
                new IntSlider("txmods.settings.min_cps", TxModsConfig.OFFHAND_MIN_CPS, TxModsConfig.OFFHAND_MAX_CPS, TxModsConfig.offhandPlaceClickerMinCps(), value -> saveCps(value, TxModsConfig.offhandPlaceClickerMaxCps())),
                new IntSlider("txmods.settings.max_cps", TxModsConfig.OFFHAND_MIN_CPS, TxModsConfig.OFFHAND_MAX_CPS, TxModsConfig.offhandPlaceClickerMaxCps(), value -> saveCps(TxModsConfig.offhandPlaceClickerMinCps(), value))
        );
        List<LayoutElement>  inputs = List.of(new IntSlider("txmods.settings.hand_size", TxModsConfig.HAND_SIZE_MIN, TxModsConfig.HAND_SIZE_MAX, TxModsConfig.handSize(), TxModsConfig::setHandSize), this.pingTarget());
        List<AbstractWidget> tweaks = new ArrayList<>();

        for (Tweak tweak : Tweak.values()) {
            if (tweak != Tweak.OFFHAND_PLACE_CLICKER)
                tweaks.add(this.checkbox(tweak));
        }

        int titleHeight   = this.font.lineHeight + SECTION_GAP;
        int clickerHeight = gridHeight(clicker.size(), columns);
        int inputsHeight  = gridHeight(inputs.size(), columns);
        int tweaksHeight  = gridHeight(tweaks.size(), columns);
        int total         = titleHeight + clickerHeight + SECTION_GAP + inputsHeight + SECTION_GAP + tweaksHeight + SECTION_GAP + CELL_HEIGHT;
        int top           = Math.max(MARGIN, (this.height - total) / 2);
        int titleWidth    = this.font.width(this.title);

        this.addRenderableWidget(new StringWidget((this.width - titleWidth) / 2, top, titleWidth, this.font.lineHeight, this.title, this.font));
        top += titleHeight;
        this.place(clicker, left, top, columns);
        top += clickerHeight + SECTION_GAP;
        this.place(inputs, left, top, columns);
        top += inputsHeight + SECTION_GAP;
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

    private LinearLayout pingTarget() {
        Component    label = Component.translatable("txmods.settings.ping_target");
        int          width = this.font.width(label);
        LinearLayout row   = LinearLayout.horizontal().spacing(GAP);
        DigitBox     box   = new DigitBox(this.font, CELL_WIDTH - width - GAP, label);
        int          value = TxModsConfig.pingTarget();

        box.setMaxLength(String.valueOf(TxModsConfig.PING_TARGET_MAX).length());
        box.setHint(Component.translatable("txmods.settings.ping_target.off"));
        box.setTooltip(Tooltip.create(Component.translatable("txmods.settings.ping_target.description")));

        if (value > 0)
            box.setValue(Integer.toString(value));

        box.setResponder(text -> TxModsConfig.setPingTarget(text.isEmpty() ? 0 : Integer.parseInt(text)));
        row.addChild(new StringWidget(width, CELL_HEIGHT, label, this.font));
        row.addChild(box);
        row.arrangeElements();

        return row;
    }

    private void place(List<? extends LayoutElement> elements, int left, int top, int columns) {
        for (int index = 0; index < elements.size(); index ++) {
            LayoutElement element = elements.get(index);

            element.setPosition(left + (index % columns) * (CELL_WIDTH + GAP), top + (index / columns) * (CELL_HEIGHT + GAP) + (CELL_HEIGHT - element.getHeight()) / 2);
            element.visitWidgets(this::addRenderableWidget);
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

    private static final class DigitBox extends EditBox {

        private DigitBox(Font font, int width, Component narration) {
            super(font, width, CELL_HEIGHT, narration);
        }

        @Override
        public void insertText(String input) {
            if (input.isEmpty()) {
                super.insertText("");

                return;
            }

            String digits = input.replaceAll("[^0-9]", "");

            if (!digits.isEmpty())
                super.insertText(digits);
        }
    }

    private static final class IntSlider extends AbstractSliderButton {

        private final String      label;
        private final int         min;
        private final int         max;
        private final IntConsumer save;
        private int               saved;

        private IntSlider(String label, int min, int max, int value, IntConsumer save) {
            super(0, 0, CELL_WIDTH, CELL_HEIGHT, Component.empty(), (double) (value - min) / (max - min));
            this.label = label;
            this.min   = min;
            this.max   = max;
            this.save  = save;
            this.saved = value;
            this.updateMessage();
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.translatable(this.label, this.current()));
        }

        @Override
        protected void applyValue() {
            int value = this.current();

            if (value == this.saved)
                return;

            this.saved = value;
            this.save.accept(value);
        }

        private int current() {
            return this.min + (int) Math.round(this.value * (this.max - this.min));
        }
    }
}
