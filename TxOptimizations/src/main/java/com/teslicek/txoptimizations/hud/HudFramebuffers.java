package com.teslicek.txoptimizations.hud;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.Window;
import com.mojang.renderpearl.api.GpuFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jspecify.annotations.Nullable;

final class HudFramebuffers {

    private final HudAreas    backAreas = new HudAreas();
    private final HudTileMask tiles     = new HudTileMask();

    private RenderTarget      back       = new TextureTarget("txoptimizations_hud_back", 1, 1, GpuFormat.RGBA8_UNORM, null);
    private RenderTarget      front      = new TextureTarget("txoptimizations_hud_front", 1, 1, GpuFormat.RGBA8_UNORM, null);
    private HudBlitAreas      frontAreas = HudBlitAreas.EMPTY;
    private HudBlitAreas      fullScreen = HudBlitAreas.EMPTY;
    private @Nullable HudBlit blit;
    private boolean           dropFrame;
    private int               serial;
    private int               catchUpSerial;
    private int               width;
    private int               height;
    private int               guiScale;

    HudFramebuffers() {
        this.resize();
    }

    void resize() {
        Window window = Minecraft.getInstance().getWindow();

        if (window.getWidth() == this.width && window.getHeight() == this.height && window.getGuiScale() == this.guiScale)
            return;

        this.width      = window.getWidth();
        this.height     = window.getHeight();
        this.guiScale   = window.getGuiScale();
        this.frontAreas = HudBlitAreas.EMPTY;
        this.fullScreen = HudBlitAreas.of(new float[] {0.0F, 0.0F, (float) this.width / this.guiScale, (float) this.height / this.guiScale});
        this.backAreas.clear();
        this.back.resize(this.width, this.height);
        this.front.resize(this.width, this.height);
        this.markForCatchUp();
    }

    boolean swap() {
        boolean swapped = !this.dropFrame;

        if (swapped) {
            Window       window        = Minecraft.getInstance().getWindow();
            RenderTarget previousFront = this.front;

            this.front      = this.back;
            this.back       = previousFront;
            this.frontAreas = this.backAreas.blitAreas(window.getGuiScaledWidth(), window.getGuiScaledHeight());
            this.serial ++;
            HudFrameOps.tiles(this.tiles, this.front, this.serial, this.guiScale);
        }

        this.backAreas.clear();

        HudFrameOps.clear(this.back);
        this.dropFrame = false;

        return swapped;
    }

    void dropFrame() {
        this.dropFrame = true;
    }

    void markForCatchUp() {
        this.catchUpSerial = this.serial;
    }

    boolean needsCatchUp() {
        return this.serial - this.catchUpSerial <= 1;
    }

    RenderTarget back() {
        return this.back;
    }

    @Nullable HudBlit frontBlit() {
        HudBlitAreas areas = this.frontAreas();

        if (areas.isEmpty())
            return null;

        if (this.blit == null || this.blit.target() != this.front || this.blit.areas() != areas)
            this.blit = new HudBlit(this.front, areas);

        return this.blit;
    }

    void include(ScreenRectangle bounds) {
        if (bounds == null)
            return;

        this.backAreas.include(bounds.left(), bounds.top(), bounds.right(), bounds.bottom());
    }

    private HudBlitAreas frontAreas() {
        if (this.frontAreas.isEmpty() || !HudShaderOverrides.isMoved())
            return this.frontAreas;

        HudBlitAreas tiled = this.tiles.areas(this.serial);

        if (tiled == null)
            return this.fullScreen;

        return tiled;
    }
}
