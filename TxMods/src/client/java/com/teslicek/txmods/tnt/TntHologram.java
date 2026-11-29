package com.teslicek.txmods.tnt;

import com.teslicek.txmods.Tweak;
import com.teslicek.txmods.TxModsConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

public final class TntHologram {

    private static final float           TEXT_SCALE    = 0.5F;
    private static final float           TEXT_Y_OFFSET = 0.35F;
    private static final TextGizmo.Style STYLE_OK      = TextGizmo.Style.forColorAndCentered(0xFF55FF55).withScale(TEXT_SCALE);
    private static final TextGizmo.Style STYLE_WARN    = TextGizmo.Style.forColorAndCentered(0xFFFFFF55).withScale(TEXT_SCALE);
    private static final TextGizmo.Style STYLE_DANGER  = TextGizmo.Style.forColorAndCentered(0xFFFF5555).withScale(TEXT_SCALE);

    private TntHologram() {
    }

    public static void emit(Frustum frustum, float partialTicks) {
        if (!TxModsConfig.enabled(Tweak.TNT_HOLOGRAM))
            return;

        Minecraft client = Minecraft.getInstance();

        if (client.level == null)
            return;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof PrimedTnt tnt))
                continue;

            if (!frustum.isVisible(tnt.getBoundingBox()))
                continue;

            float           seconds = Math.max(0.0F, (tnt.getFuse() - partialTicks + 1.0F) / 20.0F);
            long            tenths  = Math.round(seconds * 10.0);
            Vec3            pos     = tnt.getPosition(partialTicks).add(0.0, tnt.getBbHeight() + TEXT_Y_OFFSET, 0.0);
            TextGizmo.Style style   = STYLE_DANGER;

            if (seconds >= 2.0F)
                style = STYLE_OK;
            else if (seconds >= 1.0F)
                style = STYLE_WARN;

            Gizmos.billboardText(tenths / 10 + "." + tenths % 10 + "s", pos, style).setAlwaysOnTop();
        }
    }
}
