package com.teslicek.txmods;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.textures.AddressMode;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.io.IOException;
import java.io.InputStream;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

final class MinimapHeads {

    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("txmods", "minimap_heads");
    static final int        SIZE    = 256;
    static final int        WHITE_U = 4;
    static final int        WHITE_V = 4;

    private static final int FACE          = 8;
    private static final int SKIN_SIZE     = 64;
    private static final int FACE_U        = 8;
    private static final int HAT_U         = 40;
    private static final int HEAD_V        = 8;
    private static final int SLOT_WIDTH    = 2 * FACE;
    private static final int SLOTS_PER_ROW = SIZE / SLOT_WIDTH;
    private static final int SLOTS         = SLOTS_PER_ROW * (SIZE / FACE);
    private static final int WHITE_SLOT    = 0;
    private static final int WHITE         = 0xFFFFFFFF;

    private static final Map<GpuTextureView, Integer> SLOTS_BY_SKIN = new IdentityHashMap<>();

    private static Atlas        atlas;
    private static TextureSetup textureSetup;
    private static int          nextSlot = WHITE_SLOT + 1;

    private MinimapHeads() {
    }

    static void create() {
        if (atlas != null)
            throw new IllegalStateException("The minimap head atlas was already created");

        atlas        = new Atlas();
        textureSetup = TextureSetup.singleTexture(atlas.getTextureView(), atlas.getSampler());
        Minecraft.getInstance().getTextureManager().register(TEXTURE, atlas);

        try (NativeImage white = new NativeImage(SLOT_WIDTH, FACE, false)) {
            white.fillRect(0, 0, SLOT_WIDTH, FACE, WHITE);
            upload(white, WHITE_SLOT);
        }
    }

    static void reserve(int heads) {
        if (heads >= SLOTS)
            throw new IllegalStateException("The minimap head atlas holds " + (SLOTS - 1) + " heads, " + heads + " were requested in one frame");

        if (SLOTS - nextSlot >= heads)
            return;

        SLOTS_BY_SKIN.clear();
        nextSlot = WHITE_SLOT + 1;
    }

    static int slot(Identifier skin) {
        if (atlas == null)
            throw new IllegalStateException("The minimap head atlas is used before the client started");

        AbstractTexture texture = Minecraft.getInstance().getTextureManager().getTexture(skin);
        GpuTextureView  view    = texture.getTextureView();
        Integer         known   = SLOTS_BY_SKIN.get(view);

        if (known != null)
            return known;

        if (nextSlot == SLOTS)
            throw new IllegalStateException("The minimap head atlas is full, the heads of this frame were not reserved");

        int slot = nextSlot ++;

        if (texture instanceof DynamicTexture dynamic)
            uploadHead(skin, dynamic.getPixels(), slot);
        else
            uploadResourceHead(skin, slot);

        SLOTS_BY_SKIN.put(view, slot);

        return slot;
    }

    static TextureSetup textureSetup() {
        if (textureSetup == null)
            throw new IllegalStateException("The minimap head atlas is used before the client started");

        return textureSetup;
    }

    static int faceU(int slot) {
        return slot % SLOTS_PER_ROW * SLOT_WIDTH;
    }

    static int hatU(int slot) {
        return faceU(slot) + FACE;
    }

    static int headV(int slot) {
        return slot / SLOTS_PER_ROW * FACE;
    }

    private static void uploadResourceHead(Identifier skin, int slot) {
        try (InputStream input = Minecraft.getInstance().getResourceManager().getResourceOrThrow(skin).open(); NativeImage image = NativeImage.read(input)) {
            uploadHead(skin, image, slot);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read the skin " + skin + " for the minimap", exception);
        }
    }

    private static void uploadHead(Identifier skin, NativeImage image, int slot) {
        if (image == null)
            throw new IllegalStateException("The skin " + skin + " has no pixels to copy into the minimap");

        if (image.getWidth() != SKIN_SIZE || image.getHeight() != SKIN_SIZE)
            throw new IllegalStateException("The skin " + skin + " is " + image.getWidth() + "x" + image.getHeight() + " instead of " + SKIN_SIZE + "x" + SKIN_SIZE);

        try (NativeImage head = new NativeImage(SLOT_WIDTH, FACE, false)) {
            for (int y = 0; y < FACE; y ++) {
                for (int x = 0; x < FACE; x ++) {
                    head.setPixel(x, y, image.getPixel(FACE_U + x, HEAD_V + y));
                    head.setPixel(FACE + x, y, image.getPixel(HAT_U + x, HEAD_V + y));
                }
            }

            upload(head, slot);
        }
    }

    private static void upload(NativeImage image, int slot) {
        RenderSystem.getDevice().createCommandEncoder().writeToTexture(atlas.getTexture(), image, 0, 0, faceU(slot), headV(slot));
    }

    private static final class Atlas extends AbstractTexture {

        private Atlas() {
            this.texture     = RenderSystem.getDevice().createTexture("TxMods minimap heads", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, SIZE, SIZE, 1, 1);
            this.textureView = RenderSystem.getDevice().createTextureView(this.texture);
            this.sampler     = RenderSystem.getSamplerCache().getSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
        }
    }
}
