package com.teslicek.txoptimizations;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTexture;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.lwjgl.system.MemoryUtil;

public final class StaticSprites {

    private StaticSprites() {
    }

    public static boolean draw(Identifier location, List<TextureAtlasSprite> sprites, int atlasWidth, int atlasHeight, GpuTextureView[] mipViews) {
        int                      levels  = mipViews.length;
        int                      mask    = (1 << levels - 1) - 1;
        List<TextureAtlasSprite> statics = new ArrayList<>();

        if (((atlasWidth | atlasHeight) & mask) != 0)
            return false;

        for (TextureAtlasSprite sprite : sprites) {
            if (sprite.isAnimated())
                continue;

            SpriteContents contents = sprite.contents();

            if (((sprite.getX() | sprite.getY() | sprite.padding | contents.width() | contents.height()) & mask) != 0)
                return false;

            requireMips(contents, levels);
            statics.add(sprite);
        }

        statics.sort(Comparator.comparingInt(sprite -> sprite.contents().width()));

        GpuDevice            device    = RenderSystem.getDevice();
        CommandEncoder       encoder   = device.createCommandEncoder();
        int                  alignment = device.getDeviceInfo().limits().minUniformOffsetAlignment();
        List<Sheet>          sheets    = layout(location, statics, device.getDeviceInfo().limits().maxTextureSizeForFormat(GpuFormat.RGBA8_UNORM));
        List<GpuTextureView> views     = new ArrayList<>(sheets.size());
        List<Chunk>          chunks    = new ArrayList<>();
        int                  bytes     = 0;

        for (Sheet sheet : sheets) {
            GpuTextureView view = sheet.upload(location, device, encoder, levels);

            views.add(view);

            for (int first = 0; first < sheet.sprites.size(); first += AtlasAnimation.SPRITES_PER_DRAW) {
                int count  = Math.min(AtlasAnimation.SPRITES_PER_DRAW, sheet.sprites.size() - first);
                int offset = Mth.roundToward(bytes, alignment);

                chunks.add(new Chunk(sheet, view, first, count, offset));
                bytes = offset + Chunk.bytes(count);
            }
        }

        ByteBuffer data = MemoryUtil.memCalloc(bytes);

        for (Chunk chunk : chunks)
            chunk.write(data, atlasWidth, atlasHeight);

        GpuBuffer              uniforms = device.createBuffer(() -> "Static sprites " + location, GpuBuffer.USAGE_UNIFORM, data);
        CompiledRenderPipeline pipeline = RenderSystem.getCompiledPipeline(AtlasAnimation.PIPELINE, RenderPassLayouts.COLOR_ONLY.subpass(0));
        GpuSampler             sampler  = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, true);
        Supplier<String>       label    = () -> "Animate " + location;

        MemoryUtil.memFree(data);

        for (int level = 0; level < levels; level ++) {
            try (RenderPass pass = encoder.createRenderPass(label, RenderPassLayouts.COLOR_ONLY, mipViews[level], Optional.empty())) {
                pass.setPipeline(pipeline);

                for (Chunk chunk : chunks) {
                    pass.setUniform("Frames", chunk.view, sampler);
                    pass.setUniform("AnimatedSprites", uniforms.slice(chunk.offset, Chunk.bytes(chunk.count)));
                    pass.draw(AtlasAnimation.CORNERS, chunk.count, level << AtlasAnimation.LEVEL_SHIFT, 0);
                }
            }
        }

        uniforms.close();

        for (GpuTextureView view : views) {
            view.close();
            view.texture().close();
        }

        return true;
    }

    private static void requireMips(SpriteContents contents, int levels) {
        NativeImage[] images = contents.byMipLevel;

        if (images.length != levels)
            throw new IllegalStateException("Static sprite " + contents.name() + " has " + images.length + " mip levels but its atlas has " + levels);

        for (int level = 0; level < levels; level ++) {
            NativeImage image = images[level];

            if (image.format() != NativeImage.Format.RGBA || image.getWidth() != contents.width() >> level || image.getHeight() != contents.height() >> level)
                throw new IllegalStateException("Static sprite " + contents.name() + " has a " + image.format() + " " + image.getWidth() + "x" + image.getHeight() + " image at mip level " + level + " instead of RGBA " + (contents.width() >> level) + "x" + (contents.height() >> level));
        }
    }

    private static List<Sheet> layout(Identifier location, List<TextureAtlasSprite> statics, int largest) {
        List<Sheet> sheets = new ArrayList<>();
        Sheet       sheet  = null;

        for (TextureAtlasSprite sprite : statics) {
            int width = sprite.contents().width();

            if (sheet != null && sheet.width == width && sheet.add(sprite))
                continue;

            sheet = new Sheet(width, largest);

            if (!sheet.add(sprite))
                throw new IllegalStateException("Static sprite " + sprite.contents().name() + " of atlas " + location + " does not fit in a " + largest + " texture");

            sheets.add(sheet);
        }

        return sheets;
    }

    private record Chunk(Sheet sheet, GpuTextureView view, int first, int count, int offset) {

        private void write(ByteBuffer data, int atlasWidth, int atlasHeight) {
            long address = NativeWrites.at(data, this.offset, bytes(this.count));

            AtlasAnimation.putHeader(address, atlasWidth, atlasHeight);

            for (int index = 0; index < this.count; index ++)
                this.sheet.put(address + AtlasAnimation.HEADER_BYTES + (long) index * AtlasAnimation.SPRITE_BYTES, this.first + index);
        }

        private static int bytes(int count) {
            return AtlasAnimation.HEADER_BYTES + count * AtlasAnimation.SPRITE_BYTES;
        }
    }

    private static final class Sheet {

        private final int                      width;
        private final int                      largest;
        private final List<TextureAtlasSprite> sprites       = new ArrayList<>();
        private final IntArrayList             frameX        = new IntArrayList();
        private final IntArrayList             frameY        = new IntArrayList();
        private final IntArrayList             columnHeights = new IntArrayList();
        private int                            rows;

        private Sheet(int width, int largest) {
            this.width   = width;
            this.largest = largest;
        }

        private boolean add(TextureAtlasSprite sprite) {
            int height = sprite.contents().height();
            int column = this.columnHeights.size() - 1;

            if (column < 0 || this.columnHeights.getInt(column) + height > this.largest) {
                column ++;

                if ((column + 1) * this.width > this.largest || height > this.largest)
                    return false;

                this.columnHeights.add(0);
            }

            this.sprites.add(sprite);
            this.frameX.add(column * this.width);
            this.frameY.add(this.columnHeights.getInt(column));
            this.columnHeights.set(column, this.columnHeights.getInt(column) + height);
            this.rows += height;

            return true;
        }

        private GpuTextureView upload(Identifier location, GpuDevice device, CommandEncoder encoder, int levels) {
            int        columns = this.columnHeights.size();
            GpuTexture texture = device.createTexture(() -> location + " static sprites " + this.width, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, this.width * columns, this.columnHeights.intStream().max().orElseThrow(), 1, levels);

            for (int level = 0; level < levels; level ++) {
                List<ByteBuffer> pixels = new ArrayList<>(this.sprites.size());

                for (TextureAtlasSprite sprite : this.sprites)
                    pixels.add(sprite.contents().byMipLevel[level].getPixelBytes());

                GpuBufferSlice staging = encoder.transientMemory().uploadStaging(pixels, GpuFormat.RGBA8_UNORM.blockSize(), GpuBuffer.USAGE_COPY_SRC);
                int            width   = this.width >> level;
                int            row     = 0;

                for (int column = 0; column < columns; column ++) {
                    int columnRows = this.columnHeights.getInt(column) >> level;

                    encoder.copyBufferToTexture(staging, 0, row, width, this.rows >> level, texture, column * width, 0, width, columnRows, level, 0);
                    row += columnRows;
                }
            }

            return device.createTextureView(texture);
        }

        private void put(long address, int index) {
            TextureAtlasSprite sprite   = this.sprites.get(index);
            SpriteContents     contents = sprite.contents();
            int                frameX   = this.frameX.getInt(index);
            int                frameY   = this.frameY.getInt(index);

            AtlasAnimation.putSprite(address, sprite.getX(), sprite.getY(), sprite.padding, contents.width(), contents.height(), 0, frameX, frameY, frameX, frameY);
        }
    }
}
