package com.teslicek.txmods.voicechat;

import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.IntSlider;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Checkbox;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class VoiceChatScreen extends Screen {

    private static final int WIDTH       = 304;
    private static final int HALF        = 150;
    private static final int HEIGHT      = 20;
    private static final int GAP         = 4;
    private static final int THIRD       = (WIDTH - 2 * GAP) / 3;
    private static final int METER       = 6;
    private static final int LAYOUT      = 192;
    private static final int METER_BACK  = 0x80000000;
    private static final int METER_LEVEL = 0xFF55FF55;
    private static final int METER_MARK  = 0xFFFFFFFF;

    private final @Nullable Screen previous;
    private Button                 retry;
    private int                    left;
    private int                    statusY;
    private int                    meterY;

    private VoiceChatScreen(@Nullable Screen previous) {
        super(Component.translatable("txmods.voice.title"));
        this.previous = previous;
    }

    public static void open(Minecraft client) {
        client.gui.setScreen(new VoiceChatScreen(client.gui.screen()));
    }

    @Override
    protected void init() {
        TxModsConfig.VoiceChatSettings settings   = TxModsConfig.voiceChat();
        int                            right      = (this.width - WIDTH) / 2 + HALF + GAP;
        int                            titleWidth = this.font.width(this.title);
        int                            y          = Math.max(GAP, (this.height - LAYOUT) / 2);

        this.left = (this.width - WIDTH) / 2;
        this.addRenderableWidget(new StringWidget((this.width - titleWidth) / 2, y, titleWidth, this.font.lineHeight, this.title, this.font));
        y += this.font.lineHeight + 2 * GAP;
        this.statusY = y;
        y += this.font.lineHeight + 2 * GAP;
        this.addRenderableWidget(this.device(y, "txmods.voice.microphone", settings.microphone, VoiceDevices.microphones(), name -> {
            TxModsConfig.setVoiceMicrophone(name);
            VoiceChat.restartMicrophone();
        }));
        y += HEIGHT + GAP;
        this.addRenderableWidget(this.device(y, "txmods.voice.speaker", settings.speaker, VoiceDevices.speakers(), name -> {
            TxModsConfig.setVoiceSpeaker(name);
            VoiceChat.restartSpeaker();
        }));
        y += HEIGHT + GAP;
        this.addSlider(this.left, y, "txmods.voice.volume", 0, TxModsConfig.VOICE_VOLUME_MAX, settings.volume, TxModsConfig::setVoiceVolume);
        this.addSlider(right, y, "txmods.voice.microphone_volume", 0, TxModsConfig.VOICE_MICROPHONE_VOLUME_MAX, settings.microphoneVolume, TxModsConfig::setVoiceMicrophoneVolume);
        y += HEIGHT + GAP;
        this.addRenderableWidget(CycleButton.builder(VoiceActivation::label, settings.activation)
                .withValues(List.of(VoiceActivation.values()))
                .create(this.left, y, HALF, HEIGHT, Component.translatable("txmods.voice.activation"), (button, activation) -> TxModsConfig.setVoiceActivation(activation)));
        this.addSlider(right, y, "txmods.voice.threshold", TxModsConfig.VOICE_THRESHOLD_MIN, TxModsConfig.VOICE_THRESHOLD_MAX, settings.threshold, TxModsConfig::setVoiceThreshold);
        y += HEIGHT + GAP;
        this.meterY = y;
        y += METER + 2 * GAP;
        this.addCheckbox(this.left, y, "txmods.voice.mute", settings.muted, VoiceChat::setMuted);
        this.addCheckbox(right, y, "txmods.voice.deafen", settings.deafened, VoiceChat::setDeafened);
        y += HEIGHT + 2 * GAP;
        this.addRenderableWidget(Button.builder(Component.translatable("txmods.voice.players"), button -> this.minecraft.gui.setScreen(new VoicePlayersScreen(this))).bounds(this.left, y, THIRD, HEIGHT).build());
        this.retry = this.addRenderableWidget(Button.builder(Component.translatable("txmods.voice.retry"), button -> VoiceChat.retry(this.minecraft)).bounds(this.left + THIRD + GAP, y, THIRD, HEIGHT).build());
        this.retry.active = VoiceChat.retryable();
        this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).bounds(this.left + 2 * (THIRD + GAP), y, THIRD, HEIGHT).build());
    }

    @Override
    public void tick() {
        this.retry.active = VoiceChat.retryable();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);
        graphics.centeredText(this.font, VoiceChat.status(), this.width / 2, this.statusY, -1);
        graphics.fill(this.left, this.meterY, this.left + WIDTH, this.meterY + METER, METER_BACK);
        graphics.fill(this.left, this.meterY, this.left + meter(VoiceChat.microphoneLevel()), this.meterY + METER, METER_LEVEL);

        if (TxModsConfig.voiceChat().activation != VoiceActivation.VOICE)
            return;

        int mark = this.left + meter(TxModsConfig.voiceChat().threshold);

        graphics.fill(mark, this.meterY - 1, mark + 1, this.meterY + METER + 1, METER_MARK);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    private CycleButton<String> device(int y, String caption, String current, List<String> devices, Consumer<String> change) {
        List<String> values = new ArrayList<>();

        values.add("");
        values.addAll(devices);

        if (!values.contains(current))
            values.add(current);

        return CycleButton.builder(VoiceDevices::label, current)
                .withValues(values)
                .create(this.left, y, WIDTH, HEIGHT, Component.translatable(caption), (button, name) -> change.accept(name));
    }

    private void addSlider(int x, int y, String label, int min, int max, int value, IntConsumer save) {
        IntSlider slider = new IntSlider(HALF, HEIGHT, label, min, max, value, save);

        slider.setPosition(x, y);
        this.addRenderableWidget(slider);
    }

    private void addCheckbox(int x, int y, String label, boolean selected, Consumer<Boolean> change) {
        Checkbox checkbox = Checkbox.builder(Component.translatable(label), this.font)
                .selected(selected)
                .maxWidth(HALF)
                .onValueChange((box, value) -> change.accept(value))
                .build();

        checkbox.setPosition(x, y + (HEIGHT - checkbox.getHeight()) / 2);
        this.addRenderableWidget(checkbox);
    }

    private static int meter(float db) {
        float fraction = (db - TxModsConfig.VOICE_THRESHOLD_MIN) / (TxModsConfig.VOICE_THRESHOLD_MAX - TxModsConfig.VOICE_THRESHOLD_MIN);

        return Math.round(WIDTH * Math.clamp(fraction, 0.0F, 1.0F));
    }
}
