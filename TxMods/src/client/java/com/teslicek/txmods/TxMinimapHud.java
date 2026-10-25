package com.teslicek.txmods;

import com.mojang.blaze3d.platform.InputConstants;
import com.teslicek.txmods.mixin.GuiGraphicsExtractorAccessor;
import java.util.Arrays;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.TeamColor;

public final class TxMinimapHud {

    private static final int   MAP_SIZE           = 88;
    private static final int   MAP_MARGIN         = 8;
    private static final int   EFFECTS_GAP        = 4;
    private static final int   MAP_INSET          = 3;
    private static final int   HEAD_SIZE          = 8;
    private static final int   MAP_BACKGROUND     = 0xA0101010;
    private static final int   MAP_BORDER         = 0xFF606060;
    private static final int   CROSSHAIR_ARM      = 2;
    private static final int[] SCALE_TIERS        = {24, 48, 72, 96, 120, 128};
    private static final float SCALE_LERP         = 0.14F;
    private static final double TIER_STICKY       = 3.0;
    private static final int   DEFAULT_OUTLINE    = 0xFFFFFFFF;
    private static final int   FRAME_QUADS        = 7;
    private static final int   HEAD_QUADS         = 6;

    private static final MinimapRenderState MINIMAP = new MinimapRenderState();

    private static double displayedScaleRadius = SCALE_TIERS[0];
    private static int    heldTierIndex        = 0;
    private static Blip[] blips                = new Blip[0];
    private static int    blipCount;
    private static KeyMapping toggleKey;

    public static void register() {
        toggleKey = TxModsClient.key("key.txmods.minimap", InputConstants.KEY_M);
        ClientTickEvents.END_CLIENT_TICK.register(TxMinimapHud::onEndClientTick);
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> MinimapHeads.create());
    }

    public static int effectsColumnStartY(Minecraft mc) {
        if (!canShow(mc))
            return 0;

        return MAP_MARGIN + MAP_SIZE + EFFECTS_GAP;
    }

    public static int effectsRowLeft(int screenWidth, int rowWidth, Minecraft mc) {
        return canShow(mc) ? screenWidth - MAP_MARGIN - rowWidth : screenWidth - TxEffectsHud.EFFECTS_MARGIN - rowWidth;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();

        if (!canShow(mc))
            return;

        Level level = mc.level;
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        Vec3  selfPos     = mc.player.getPosition(partialTick);
        float yaw           = Mth.rotLerp(partialTick, mc.player.yRotO, mc.player.getYRot());
        float sinYaw        = Mth.sin(yaw * Mth.DEG_TO_RAD);
        float cosYaw        = Mth.cos(yaw * Mth.DEG_TO_RAD);

        MapRect map = MapRect.from(graphics.guiWidth());

        collectBlips(level, mc.player, selfPos, partialTick, sinYaw, cosYaw);

        double targetRadius = targetScaleRadius();
        float  lerp         = scaleLerp(deltaTracker);

        displayedScaleRadius = Mth.lerp(lerp, displayedScaleRadius, targetRadius);

        double pxPerBlock = map.plotRadiusPx / displayedScaleRadius;

        MinimapRenderState minimap = MINIMAP.begin(graphics.pose(), new ScreenRectangle(map.left, map.top, MAP_SIZE, MAP_SIZE), FRAME_QUADS + blipCount * HEAD_QUADS);

        requireUnclipped(graphics, minimap.bounds());
        MinimapHeads.reserve(blipCount);
        minimap.fill(map.left, map.top, map.right, map.bottom, MAP_BACKGROUND);
        minimap.outline(map.left, map.top, MAP_SIZE, MAP_SIZE, MAP_BORDER);

        Scoreboard scoreboard = level.getScoreboard();

        for (int index = 0; index < blipCount; index ++) {
            Blip blip = blips[index];
            int  x    = map.centerX + Math.round(blip.right * (float) pxPerBlock) - HEAD_SIZE / 2;
            int  y    = map.centerY - Math.round(blip.forward * (float) pxPerBlock) - HEAD_SIZE / 2;

            drawPlayerHead(minimap, blip.player.getSkin(), map.clampX(x), map.clampY(y), outlineColor(scoreboard, blip.player));
        }

        drawCrosshair(minimap, map.centerX, map.centerY);
        ((GuiGraphicsExtractorAccessor) graphics).txmods$getGuiRenderState().addGuiElement(minimap);
    }

    private static void requireUnclipped(GuiGraphicsExtractor graphics, ScreenRectangle bounds) {
        int right  = bounds.right() - 1;
        int bottom = bounds.bottom() - 1;

        if (!graphics.containsPointInScissor(bounds.left(), bounds.top()) || !graphics.containsPointInScissor(right, bounds.top()) || !graphics.containsPointInScissor(bounds.left(), bottom) || !graphics.containsPointInScissor(right, bottom))
            throw new IllegalStateException("A scissor area clips the minimap at " + bounds);
    }

    private static boolean canShow(Minecraft mc) {
        return TxModsConfig.minimap() && TxModsClient.isHudVisible(mc);
    }

    private static void onEndClientTick(Minecraft client) {
        while (toggleKey.consumeClick()) {
            if (!TxModsConfig.enabled(Tweak.MINIMAP))
                continue;

            boolean enabled = !TxModsConfig.minimap();
            TxModsConfig.setMinimap(enabled);
            TxModsClient.overlayToggle(client, "Minimap", enabled);
        }
    }

    private static double targetScaleRadius() {
        if (blipCount == 0) {
            heldTierIndex = 0;
            return SCALE_TIERS[0];
        }

        double closest = blips[0].distance;

        for (int i = 0; i < heldTierIndex; i++) {
            if (closest <= SCALE_TIERS[i]) {
                heldTierIndex = i;
                return SCALE_TIERS[i];
            }
        }

        if (closest <= SCALE_TIERS[heldTierIndex] + TIER_STICKY)
            return SCALE_TIERS[heldTierIndex];

        for (int i = heldTierIndex + 1; i < SCALE_TIERS.length; i++) {
            if (closest <= SCALE_TIERS[i]) {
                heldTierIndex = i;
                return SCALE_TIERS[i];
            }
        }

        heldTierIndex = SCALE_TIERS.length - 1;
        return SCALE_TIERS[heldTierIndex];
    }

    private static float scaleLerp(DeltaTracker deltaTracker) {
        float tickDelta = deltaTracker.getGameTimeDeltaTicks();

        if (tickDelta <= 0.0F)
            return SCALE_LERP;

        return 1.0F - (float) Math.pow(1.0F - SCALE_LERP, tickDelta);
    }

    private static void collectBlips(Level level, Player self, Vec3 selfPos, float partialTick, float sinYaw, float cosYaw) {
        int previousCount = blipCount;

        blipCount = 0;

        for (Player candidate : level.players()) {
            if (candidate == self || candidate.isSpectator() || candidate.isRemoved())
                continue;

            if (!(candidate instanceof AbstractClientPlayer client))
                continue;

            Vec3   pos     = client.getPosition(partialTick);
            double dx      = pos.x - selfPos.x;
            double dz      = pos.z - selfPos.z;
            float  forward = (float) (-dx * sinYaw + dz * cosYaw);
            float  right   = (float) (-dx * cosYaw - dz * sinYaw);

            addBlip(client, forward, right, Math.hypot(forward, right));
        }

        for (int index = blipCount; index < previousCount; index ++)
            blips[index].player = null;
    }

    private static void addBlip(AbstractClientPlayer player, float forward, float right, double distance) {
        if (blipCount == blips.length) {
            blips = Arrays.copyOf(blips, Math.max(1, blipCount * 2));

            for (int index = blipCount; index < blips.length; index ++)
                blips[index] = new Blip();
        }

        int  slot = blipCount ++;
        Blip blip = blips[slot];

        blip.player   = player;
        blip.forward  = forward;
        blip.right    = right;
        blip.distance = distance;

        while (slot > 0 && blips[slot - 1].distance > distance) {
            blips[slot] = blips[slot - 1];
            slot --;
        }

        blips[slot] = blip;
    }

    private static int outlineColor(Scoreboard scoreboard, Player player) {
        PlayerTeam team = scoreboard.getPlayersTeam(player.getScoreboardName());

        if (team == null)
            return DEFAULT_OUTLINE;

        Optional<TeamColor> color = team.getColor();

        if (color.isEmpty())
            return DEFAULT_OUTLINE;

        return 0xFF000000 | color.get().rgb();
    }

    private static void drawCrosshair(MinimapRenderState minimap, int centerX, int centerY) {
        minimap.fill(centerX - CROSSHAIR_ARM, centerY, centerX + CROSSHAIR_ARM + 1, centerY + 1, MAP_BORDER);
        minimap.fill(centerX, centerY - CROSSHAIR_ARM, centerX + 1, centerY + CROSSHAIR_ARM + 1, MAP_BORDER);
    }

    private static void drawPlayerHead(MinimapRenderState minimap, PlayerSkin skin, int x, int y, int outlineColor) {
        minimap.outline(x - 1, y - 1, HEAD_SIZE + 2, HEAD_SIZE + 2, outlineColor);

        int slot = MinimapHeads.slot(skin.body().texturePath());

        minimap.blit(x, y, HEAD_SIZE, MinimapHeads.faceU(slot), MinimapHeads.headV(slot));
        minimap.blit(x, y, HEAD_SIZE, MinimapHeads.hatU(slot), MinimapHeads.headV(slot));
    }

    private static final class Blip {

        private AbstractClientPlayer player;
        private float                forward;
        private float                right;
        private double               distance;
    }

    private record MapRect(int left, int top, int right, int bottom, int centerX, int centerY, int headMinX, int headMaxX, int headMinY, int headMaxY, double plotRadiusPx) {

        static MapRect from(int screenWidth) {
            int right  = screenWidth - MAP_MARGIN;
            int left   = right - MAP_SIZE;
            int top    = MAP_MARGIN;
            int bottom = top + MAP_SIZE;
            int cx     = left + MAP_SIZE / 2;
            int cy     = top + MAP_SIZE / 2;
            int minX   = left + MAP_INSET;
            int maxX   = right - MAP_INSET - HEAD_SIZE;
            int minY   = top + MAP_INSET;
            int maxY   = bottom - MAP_INSET - HEAD_SIZE;
            double plotRadius = Math.min(
                Math.min(cx - minX - HEAD_SIZE / 2.0, maxX + HEAD_SIZE / 2.0 - cx),
                Math.min(cy - minY - HEAD_SIZE / 2.0, maxY + HEAD_SIZE / 2.0 - cy)
            );

            return new MapRect(left, top, right, bottom, cx, cy, minX, maxX, minY, maxY, plotRadius);
        }

        int clampX(int x) {
            return Mth.clamp(x, headMinX, headMaxX);
        }

        int clampY(int y) {
            return Mth.clamp(y, headMinY, headMaxY);
        }
    }
}
