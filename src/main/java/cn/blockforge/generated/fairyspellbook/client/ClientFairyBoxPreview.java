package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxPreview;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.item.ItemStack;

/** 物品栏悬停在妖精之匣上时画出来的预览框：每只妖精一行，有名字、血量条和身上的装备。 */
public class ClientFairyBoxPreview implements ClientTooltipComponent {
   private static final int PANEL_WIDTH = 152;
   private static final int ROW_HEIGHT = 18;
   private static final int PADDING = 3;
   private static final int NAME_WIDTH = 64;
   private static final int BAR_WIDTH = 36;
   private static final int BAR_HEIGHT = 4;
   private static final int ARMOR_X_OFFSET = 84;

   private final FairyBoxPreview preview;

   public ClientFairyBoxPreview(FairyBoxPreview preview) {
      this.preview = preview;
   }

   public int getHeight() {
      return this.preview.rows().size() * ROW_HEIGHT + PADDING * 2;
   }

   public int getWidth(Font font) {
      return PANEL_WIDTH;
   }

   /** 文字都放在 renderImage 里画，免得被面板底色盖住。 */
   public void renderText(Font font, int x, int y, org.joml.Matrix4f matrix, net.minecraft.client.renderer.MultiBufferSource.BufferSource buffer) {
   }

   public void renderImage(Font font, int x, int y, GuiGraphics graphics) {
      int panelHeight = this.getHeight();
      // 橡木色预览面板，和匣子界面统一。
      graphics.fill(x - 1, y - 1, x + PANEL_WIDTH + 1, y + panelHeight + 1, 0xFF3B2412);
      graphics.fill(x, y, x + PANEL_WIDTH, y + panelHeight, 0xFFC9A26E);
      graphics.fill(x, y, x + PANEL_WIDTH, y + 1, 0xFFEBD0A0);
      graphics.fill(x, y, x + 1, y + panelHeight, 0xFFEBD0A0);
      graphics.fill(x, y + panelHeight - 1, x + PANEL_WIDTH, y + panelHeight, 0xFF7A5630);
      graphics.fill(x + PANEL_WIDTH - 1, y, x + PANEL_WIDTH, y + panelHeight, 0xFF7A5630);
      long gameTime = this.currentGameTime();
      for (int i = 0; i < this.preview.rows().size(); i++) {
         FairyBoxPreview.Row row = this.preview.rows().get(i);
         int rowY = y + PADDING + i * ROW_HEIGHT;
         if (i > 0) {
            graphics.fill(x + 2, rowY - 1, x + PANEL_WIDTH - 2, rowY, 0x803B2412);
         }

         String name = font.plainSubstrByWidth(row.name(), NAME_WIDTH);
         graphics.drawString(font, name, x + 4, rowY + 1, row.customName() ? 0xFF2E5E1E : 0xFF35220F, false);
         float current = FairyBoxData.healedHealth(row.baseHealth(), row.maxHealth(), row.storedAt(), gameTime);
         float ratio = row.maxHealth() <= 0.0F ? 1.0F : Math.max(0.0F, Math.min(1.0F, current / row.maxHealth()));
         int barX = x + 4;
         int barY = rowY + 10;
         graphics.fill(barX, barY, barX + BAR_WIDTH, barY + BAR_HEIGHT, 0xFF4A2E16);
         int fillWidth = Math.max(1, Math.round(BAR_WIDTH * ratio));
         int barColor = ratio < 0.25F ? 0xFFD83C3C : ratio < 0.5F ? 0xFFE0B83C : 0xFF4CC24A;
         graphics.fill(barX, barY, barX + fillWidth, barY + BAR_HEIGHT, barColor);
         String healthText = Math.round(current) + "/" + Math.round(row.maxHealth());
         graphics.drawString(font, healthText, barX + BAR_WIDTH + 3, rowY + 8, 0xFF35220F, false);
         ItemStack[] armor = row.armor();
         for (int slot = 0; slot < armor.length; slot++) {
            int itemX = x + ARMOR_X_OFFSET + slot * 16;
            int itemY = rowY + 1;
            graphics.fill(itemX, itemY, itemX + 16, itemY + 16, 0xFF8A6539);
            graphics.fill(itemX, itemY, itemX + 16, itemY + 1, 0xFF6E4E2C);
            graphics.fill(itemX, itemY, itemX + 1, itemY + 16, 0xFF6E4E2C);
            graphics.fill(itemX, itemY + 15, itemX + 16, itemY + 16, 0xFFC9A26B);
            graphics.fill(itemX + 15, itemY, itemX + 16, itemY + 16, 0xFFC9A26B);
            if (armor[slot] != null && !armor[slot].isEmpty()) {
               graphics.renderItem(armor[slot], itemX, itemY);
            }
         }
      }
   }

   private long currentGameTime() {
      @Nullable
      var level = Minecraft.getInstance().level;
      return level == null ? 0L : level.getGameTime();
   }
}
