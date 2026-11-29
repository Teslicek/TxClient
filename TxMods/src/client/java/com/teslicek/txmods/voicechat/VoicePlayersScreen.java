package com.teslicek.txmods.voicechat;

import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.ui.IntSlider;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

final class VoicePlayersScreen extends Screen {

    private static final int BAND         = HeaderAndFooterLayout.DEFAULT_HEADER_AND_FOOTER_HEIGHT;
    private static final int ROW_WIDTH    = 304;
    private static final int ENTRY_HEIGHT = 24;
    private static final int ICON         = 16;
    private static final int GAP          = 4;
    private static final int HEIGHT       = 20;
    private static final int SLIDER       = 120;
    private static final int MUTE         = 56;
    private static final int DONE         = 200;
    private static final int NAME_COLOR   = 0xFFFFFFFF;
    private static final int EMPTY_COLOR  = 0xFFA0A0A0;

    private final Screen                previous;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this);
    private PlayerList                  list;
    private List<VoicePackets.State>    shown  = List.of();

    VoicePlayersScreen(Screen previous) {
        super(Component.translatable("txmods.voice.players.title"));
        this.previous = previous;
    }

    @Override
    protected void init() {
        this.shown = List.of();
        this.layout.addTitleHeader(this.title, this.font);
        this.list = this.layout.addToContents(new PlayerList(this.minecraft));
        this.layout.addToFooter(Button.builder(CommonComponents.GUI_DONE, button -> this.onClose()).width(DONE).build());
        this.layout.visitWidgets(this::addRenderableWidget);
        this.repositionElements();
        this.refresh();
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        this.list.updateSize(this.width, this.layout);
    }

    @Override
    public void tick() {
        this.refresh();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a) {
        super.extractRenderState(graphics, mouseX, mouseY, a);

        if (this.shown.isEmpty())
            graphics.centeredText(this.font, Component.translatable("txmods.voice.players.empty"), this.width / 2, this.height / 2, EMPTY_COLOR);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.previous);
    }

    private void refresh() {
        LocalPlayer self = this.minecraft.player;

        if (self == null)
            return;

        List<VoicePackets.State> players = VoiceChat.players(self);

        if (players.equals(this.shown))
            return;

        Map<VoicePackets.State, PlayerEntry> existing = this.list.children().stream().collect(Collectors.toMap(entry -> entry.state, entry -> entry));

        this.shown = players;
        this.list.replaceEntries(players.stream().map(state -> existing.computeIfAbsent(state, PlayerEntry::new)).toList());
    }

    private static Component muteLabel(boolean muted) {
        return Component.translatable(muted ? "txmods.voice.players.unmute" : "txmods.voice.players.mute");
    }

    private final class PlayerList extends ContainerObjectSelectionList<PlayerEntry> {

        PlayerList(Minecraft client) {
            super(client, VoicePlayersScreen.this.width, VoicePlayersScreen.this.height - BAND * 2, BAND, ENTRY_HEIGHT);
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }
    }

    private final class PlayerEntry extends ContainerObjectSelectionList.Entry<PlayerEntry> {

        private final VoicePackets.State   state;
        private final Component            name;
        private final IntSlider            volume;
        private final Button               mute;
        private final List<AbstractWidget> widgets;

        PlayerEntry(VoicePackets.State state) {
            UUID                     player = state.player();
            TxModsConfig.VoicePlayer voice  = TxModsConfig.voicePlayer(player);

            this.state   = state;
            this.name    = Component.literal(state.name());
            this.volume  = new IntSlider(SLIDER, HEIGHT, "txmods.voice.volume", 0, TxModsConfig.VOICE_VOLUME_MAX, voice.volume(), value -> TxModsConfig.setVoicePlayerVolume(player, value));
            this.mute    = Button.builder(muteLabel(voice.muted()), button -> {
                boolean muted = !TxModsConfig.voicePlayer(player).muted();

                TxModsConfig.setVoicePlayerMuted(player, muted);
                button.setMessage(muteLabel(muted));
            }).size(MUTE, HEIGHT).build();
            this.widgets = List.of(this.volume, this.mute);
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float a) {
            int middle = this.getContentYMiddle();

            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, VoiceChat.playerIcon(this.state).sprite(), this.getContentX(), middle - ICON / 2, ICON, ICON);
            graphics.text(VoicePlayersScreen.this.font, this.name, this.getContentX() + ICON + GAP, middle - VoicePlayersScreen.this.font.lineHeight / 2, NAME_COLOR);
            this.mute.setPosition(this.getContentRight() - MUTE, middle - HEIGHT / 2);
            this.volume.setPosition(this.mute.getX() - GAP - SLIDER, middle - HEIGHT / 2);
            this.volume.extractRenderState(graphics, mouseX, mouseY, a);
            this.mute.extractRenderState(graphics, mouseX, mouseY, a);
        }

        @Override
        public List<? extends AbstractWidget> children() {
            return this.widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return this.widgets;
        }
    }
}
