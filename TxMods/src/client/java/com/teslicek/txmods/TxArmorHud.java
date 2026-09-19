package com.teslicek.txmods;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class TxArmorHud {

    private static final Identifier HOTBAR_TEXTURE             = Identifier.withDefaultNamespace("textures/gui/sprites/hud/hotbar.png");
    private static final int        HOTBAR_TEXTURE_WIDTH         = 182;
    private static final int        HOTBAR_TEXTURE_HEIGHT        = 22;
    private static final int        HOTBAR_SLOT_TEX_X_BASE       = 1;
    private static final int        SLOT_STEP                    = 20;
    private static final int        SLOT_WIDTH                   = 20;
    private static final int        SLOT_HEIGHT                  = 22;
    private static final int        ITEM_INSET                   = 2;
    private static final int        ITEM_Y_OFFSET_FROM_TOP       = 3;
    private static final int        ARMOR_STRIP_GAP_OFFHAND_SIDE = 16;
    private static final int        ARMOR_STRIP_GAP_HOTBAR_SIDE  = 10;
    private static final int        ARMOR_SCREEN_NUDGE_LEFT      = 6;
    private static final int        HOTBAR_LEFT_FROM_CENTER      = 91;
    private static final int        OFFHAND_LEFT_SLOT_WIDTH      = 29;
    private static final int        SLOT_OUTLINE                 = -16777216;

    private static final EquipmentSlot[] ARMOR_ORDER = {
        EquipmentSlot.HEAD,
        EquipmentSlot.CHEST,
        EquipmentSlot.LEGS,
        EquipmentSlot.FEET
    };

    private static void drawSlotOuterOutline(GuiGraphicsExtractor graphics, int slotLeft, int barTop, boolean drawLeftEdge) {
        int l = slotLeft;
        int t = barTop;
        int r = l + SLOT_WIDTH;
        int b = t + SLOT_HEIGHT;

        graphics.horizontalLine(l - 1, r, b, SLOT_OUTLINE);

        if (drawLeftEdge)
            graphics.verticalLine(l - 1, t - 1, b, SLOT_OUTLINE);

        graphics.verticalLine(r, t - 1, b, SLOT_OUTLINE);
    }

    private TxArmorHud() {
    }

    private static int hotbarTextureColumn(int index, int count) {
        if (count == 1)
            return 4;

        return Math.round(index * 8.0F / (float) (count - 1));
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();

        if (mc.gui.hud.isHidden())
            return;

        if (mc.player == null)
            return;

        if (mc.gui.screen() != null && mc.level == null)
            return;

        if (mc.level == null)
            return;

        Player player = mc.player;
        List<ItemStack> worn = new ArrayList<>();

        for (EquipmentSlot slot : ARMOR_ORDER) {
            ItemStack piece = player.getItemBySlot(slot);

            if (!piece.isEmpty())
                worn.add(piece);
        }

        if (worn.isEmpty())
            return;

        int              n            = worn.size();
        int              screenCenter = graphics.guiWidth() / 2;
        HumanoidArm      offhandSide  = player.getMainArm().getOpposite();
        int              helmetLeft;

        if (offhandSide == HumanoidArm.LEFT) {
            int offhandSpriteLeft = screenCenter - HOTBAR_LEFT_FROM_CENTER - OFFHAND_LEFT_SLOT_WIDTH;
            helmetLeft            = offhandSpriteLeft - ARMOR_STRIP_GAP_OFFHAND_SIDE - n * SLOT_STEP - ARMOR_SCREEN_NUDGE_LEFT;
        }
        else {
            int hotbarLeftEdge = screenCenter - HOTBAR_LEFT_FROM_CENTER;
            helmetLeft         = hotbarLeftEdge - ARMOR_STRIP_GAP_HOTBAR_SIDE - n * SLOT_STEP - ARMOR_SCREEN_NUDGE_LEFT;
        }

        int barTop = graphics.guiHeight() - SLOT_HEIGHT;
        int itemY  = graphics.guiHeight() - 16 - ITEM_Y_OFFSET_FROM_TOP;
        Font font  = mc.font;
        int  seed  = 900;

        for (int i = 0; i < n; i++) {
            int slotLeft = helmetLeft + i * SLOT_STEP;
            int itemX    = slotLeft + ITEM_INSET;
            int textureX = HOTBAR_SLOT_TEX_X_BASE + hotbarTextureColumn(i, n) * SLOT_STEP;

            graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                HOTBAR_TEXTURE,
                slotLeft,
                barTop,
                (float) textureX,
                0.0F,
                SLOT_WIDTH,
                SLOT_HEIGHT,
                HOTBAR_TEXTURE_WIDTH,
                HOTBAR_TEXTURE_HEIGHT
            );
            drawSlotOuterOutline(graphics, slotLeft, barTop, i == 0);

            ItemStack stack = worn.get(i);
            float     pop    = stack.getPopTime() - deltaTracker.getGameTimeDeltaPartialTick(false);

            if (pop > 0.0F) {
                float squeeze = 1.0F + pop / 5.0F;
                graphics.pose().pushMatrix();
                graphics.pose().translate(itemX + 8, itemY + 12);
                graphics.pose().scale(1.0F / squeeze, (squeeze + 1.0F) / 2.0F);
                graphics.pose().translate(-(itemX + 8), -(itemY + 12));
            }

            graphics.item(player, stack, itemX, itemY, seed++);

            if (pop > 0.0F)
                graphics.pose().popMatrix();

            graphics.itemDecorations(font, stack, itemX, itemY);
        }
    }
}
