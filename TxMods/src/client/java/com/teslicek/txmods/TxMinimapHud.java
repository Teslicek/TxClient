package com.teslicek.txmods;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;

public final class TxMinimapHud {

    private static final int   MAP_SIZE           = 88;
    private static final int   MAP_MARGIN         = 8;
    private static final int   EFFECTS_GAP        = 4;
    private static final int   MAP_INSET          = 3;
    private static final int   RADIUS_BLOCKS      = 128;
    private static final int   HEAD_SIZE          = 8;
    private static final int   MAP_BACKGROUND     = 0xA0101010;
    private static final int   MAP_BORDER         = 0xFF606060;
    private static final int   CROSSHAIR_ARM      = 2;
    private static final int[] SCALE_TIERS        = {24, 48, 72, 96, 120, 128};
    private static final float SCALE_LERP         = 0.14F;
    private static final double TIER_STICKY       = 3.0;
    private static final int   DEFAULT_OUTLINE    = 0xFFFFFFFF;
    private static final int   SKIN_TEX           = 64;

    private static double displayedScaleRadius = SCALE_TIERS[0];
    private static int    heldTierIndex        = 0;
    private static KeyMapping toggleKey;

    public static void register() {
        toggleKey = TxModsClient.key("key.txmods.minimap", InputConstants.KEY_M);
        ClientTickEvents.END_CLIENT_TICK.register(TxMinimapHud::onEndClientTick);
    }

    public static int effectsColumnStartY(Minecraft mc) {
        if (!canShow(mc))
            return 0;

        return MAP_MARGIN + MAP_SIZE + EFFECTS_GAP;
    }

    public static int effectsRowLeft(int screenWidth, int rowWidth, Minecraft mc) {
        return canShow(mc) ? screenWidth - MAP_MARGIN - rowWidth : screenWidth - 6 - rowWidth;
    }

    public static boolean isMinimapShowing(Minecraft mc) {
        return canShow(mc);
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
        List<Blip> blips = collectBlips(level, mc.player, selfPos, partialTick, sinYaw, cosYaw);

        double targetRadius = targetScaleRadius(blips);
        float  lerp         = scaleLerp(deltaTracker);

        displayedScaleRadius = Mth.lerp(lerp, displayedScaleRadius, targetRadius);

        double pxPerBlock = map.plotRadiusPx / displayedScaleRadius;

        graphics.fill(map.left, map.top, map.right, map.bottom, MAP_BACKGROUND);
        graphics.outline(map.left, map.top, MAP_SIZE, MAP_SIZE, MAP_BORDER);

        Scoreboard scoreboard = level.getScoreboard();

        for (Blip blip : blips) {
            int x = map.centerX + Math.round(blip.right * (float) pxPerBlock) - HEAD_SIZE / 2;
            int y = map.centerY - Math.round(blip.forward * (float) pxPerBlock) - HEAD_SIZE / 2;

            drawPlayerHead(graphics, blip.player.getSkin(), map.clampX(x), map.clampY(y), outlineColor(scoreboard, blip.player));
        }

        drawCrosshair(graphics, map.centerX, map.centerY);
    }

    private static boolean canShow(Minecraft mc) {
        if (!TxModsConfig.minimap())
            return false;

        if (mc.gui.hud.isHidden() || mc.player == null)
            return false;

        if (mc.gui.screen() != null && mc.level == null)
            return false;

        return mc.level != null;
    }

    private static void onEndClientTick(Minecraft client) {
        if (toggleKey == null)
            return;

        while (toggleKey.consumeClick()) {
            boolean enabled = !TxModsConfig.minimap();
            TxModsConfig.setMinimap(enabled);
            TxModsClient.overlayToggle(client, "Minimap", enabled);
        }
    }

    private static double targetScaleRadius(List<Blip> blips) {
        if (blips.isEmpty()) {
            heldTierIndex = 0;
            return SCALE_TIERS[0];
        }

        for (int i = 0; i < heldTierIndex; i++) {
            if (anyWithin(blips, i, 0.0)) {
                heldTierIndex = i;
                return SCALE_TIERS[i];
            }
        }

        if (anyWithin(blips, heldTierIndex, TIER_STICKY))
            return SCALE_TIERS[heldTierIndex];

        for (int i = heldTierIndex + 1; i < SCALE_TIERS.length; i++) {
            if (anyWithin(blips, i, 0.0)) {
                heldTierIndex = i;
                return SCALE_TIERS[i];
            }
        }

        heldTierIndex = SCALE_TIERS.length - 1;
        return RADIUS_BLOCKS;
    }

    private static boolean anyWithin(List<Blip> blips, int tierIndex, double extraBlocks) {
        double limit = SCALE_TIERS[tierIndex] + extraBlocks;

        for (Blip blip : blips) {
            if (blip.distance() <= limit)
                return true;
        }

        return false;
    }

    private static float scaleLerp(DeltaTracker deltaTracker) {
        float tickDelta = deltaTracker.getGameTimeDeltaTicks();

        if (tickDelta <= 0.0F)
            return SCALE_LERP;

        return 1.0F - (float) Math.pow(1.0F - SCALE_LERP, tickDelta);
    }

    private static List<Blip> collectBlips(Level level, Player self, Vec3 selfPos, float partialTick, float sinYaw, float cosYaw) {
        List<Blip> blips = new ArrayList<>();

        for (Player candidate : level.players()) {
            if (candidate == self || candidate.isSpectator() || candidate.isRemoved())
                continue;

            if (!(candidate instanceof AbstractClientPlayer client))
                continue;

            Vec3 pos = client.getPosition(partialTick);
            double dx = pos.x - selfPos.x;
            double dz = pos.z - selfPos.z;

            blips.add(new Blip(
                client,
                (float) (-dx * sinYaw + dz * cosYaw),
                (float) (-dx * cosYaw - dz * sinYaw)
            ));
        }

        blips.sort(Comparator.comparingDouble(Blip::distance));
        return blips;
    }

    private static int outlineColor(Scoreboard scoreboard, Player player) {
        PlayerTeam team = scoreboard.getPlayersTeam(player.getScoreboardName());

        if (team == null)
            return DEFAULT_OUTLINE;

        return team.getColor()
            .map(color -> 0xFF000000 | color.rgb())
            .orElse(DEFAULT_OUTLINE);
    }

    private static void drawCrosshair(GuiGraphicsExtractor graphics, int centerX, int centerY) {
        graphics.fill(centerX - CROSSHAIR_ARM, centerY, centerX + CROSSHAIR_ARM + 1, centerY + 1, MAP_BORDER);
        graphics.fill(centerX, centerY - CROSSHAIR_ARM, centerX + 1, centerY + CROSSHAIR_ARM + 1, MAP_BORDER);
    }

    private static void drawPlayerHead(GuiGraphicsExtractor graphics, PlayerSkin skin, int x, int y, int outlineColor) {
        graphics.outline(x - 1, y - 1, HEAD_SIZE + 2, HEAD_SIZE + 2, outlineColor);

        Identifier texture = skin.body().texturePath();

        blitFace(graphics, texture, x, y, 8.0F, 8.0F);
        blitFace(graphics, texture, x, y, 40.0F, 8.0F);
    }

    private static void blitFace(GuiGraphicsExtractor graphics, Identifier texture, int x, int y, float u, float v) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, u, v, HEAD_SIZE, HEAD_SIZE, SKIN_TEX, SKIN_TEX);
    }

    private record Blip(AbstractClientPlayer player, float forward, float right) {
        double distance() {
            return Math.hypot(forward, right);
        }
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
