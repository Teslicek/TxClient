package com.teslicek.txmods.tnt;

import com.teslicek.txmods.TxModsConfig;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

public final class TntHologram {

    private static final int   COLOR_OK      = 0xFF55FF55;
    private static final int   COLOR_WARN    = 0xFFFFFF55;
    private static final int   COLOR_DANGER  = 0xFFFF5555;
    private static final float TEXT_SCALE    = 0.5F;
    private static final float TEXT_Y_OFFSET = 0.35F;

    private TntHologram() {
    }

    public static void emit(Frustum frustum, float partialTicks) {
        if (!TxModsConfig.tntHologram())
            return;

        Minecraft client = Minecraft.getInstance();

        if (client.level == null)
            return;

        for (Entity entity : client.level.entitiesForRendering()) {
            if (!(entity instanceof PrimedTnt tnt))
                continue;

            if (!frustum.isVisible(tnt.getBoundingBox()))
                continue;

            float seconds = Math.max(0.0F, (tnt.getFuse() - partialTicks + 1.0F) / 20.0F);
            Vec3  pos     = tnt.getPosition(partialTicks).add(0.0, tnt.getBbHeight() + TEXT_Y_OFFSET, 0.0);
            int   color   = COLOR_DANGER;

            if (seconds >= 2.0F)
                color = COLOR_OK;
            else if (seconds >= 1.0F)
                color = COLOR_WARN;

            Gizmos.billboardText(
                    String.format(Locale.ROOT, "%.1fs", seconds),
                    pos,
                    TextGizmo.Style.forColorAndCentered(color).withScale(TEXT_SCALE))
                .setAlwaysOnTop();
        }
    }
}
