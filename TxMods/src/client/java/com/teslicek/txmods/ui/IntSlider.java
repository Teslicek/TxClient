package com.teslicek.txmods.ui;

import java.util.function.IntConsumer;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

public final class IntSlider extends AbstractSliderButton {

    private final String      label;
    private final int         min;
    private final int         max;
    private final IntConsumer save;
    private int               saved;

    public IntSlider(int width, int height, String label, int min, int max, int value, IntConsumer save) {
        super(0, 0, width, height, Component.empty(), (double) (value - min) / (max - min));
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
