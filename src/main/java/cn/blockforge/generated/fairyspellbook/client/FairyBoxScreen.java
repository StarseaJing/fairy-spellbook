package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import cn.blockforge.generated.fairyspellbook.network.FairyBoxMovePacket;
import cn.blockforge.generated.fairyspellbook.network.FairyBoxOpenPacket;
import cn.blockforge.generated.fairyspellbook.network.ModNetwork;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

/** 妖精之匣的界面：橡木风格面板，显示每只妖精的模型、名字、血量、装备和法术卷轴，还能上下调整放出顺序。 */
public class FairyBoxScreen extends Screen {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/fairy_box_panel.png");
   // 和女仆妖精界面一致的状态条美术：车万女仆风格的槽 + 填充，再加原版心形图标
   private static final ResourceLocation STAT_BAR = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/stat_bar.png");
   private static final ResourceLocation STAT_HEALTH_FILL = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/stat_health_fill.png");
   private static final ResourceLocation ORIGINAL_ICONS = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/icons.png");
   private static final int ORIGINAL_ICONS_SIZE = 256;
   private static final int ORIGINAL_ICON_SIZE = 9;
   // 原版心形要先画黑色底图（16,0），再叠上红色心形（52,0）
   private static final int HEART_CONTAINER_U = 16;
   private static final int HEART_ICON_U = 52;
   private static final int HEART_ICON_V = 0;
   private static final int PANEL_WIDTH = 340;
   private static final int PANEL_HEIGHT = 216;
   private static final int TITLE_Y = 6;
   private static final int ROW_X = 10;
   private static final int ROW_Y = 22;
   private static final int ROW_WIDTH = 320;
   private static final int ROW_HEIGHT = 44;
   private static final int ROW_INNER_HEIGHT = 42;
   private static final int MOVE_BUTTON_X = 272;
   private static final int MOVE_BUTTON_WIDTH = 44;
   private static final int MOVE_BUTTON_HEIGHT = 14;
   private static final int MOVE_UP_Y = 5;
   private static final int MOVE_DOWN_Y = 23;
   private static final int MODEL_X = 28;
   private static final int MODEL_Y = 38;
   private static final int MODEL_SCALE = 17;
   private static final int NAME_X = 52;
   private static final int NAME_Y = 4;
   private static final int NAME_WIDTH = 84;
   // 生命条：和女仆妖精界面同一个 43x9 槽、39x5 填充，条的右边是原版心形和当前生命值
   private static final int STAT_BAR_X = NAME_X;
   private static final int STAT_BAR_Y = 18;
   private static final int STAT_BAR_WIDTH = 43;
   private static final int STAT_BAR_HEIGHT = 9;
   private static final int STAT_BAR_FILL_OFFSET = 2;
   private static final int STAT_BAR_INNER_WIDTH = STAT_BAR_WIDTH - STAT_BAR_FILL_OFFSET * 2;
   private static final int STAT_BAR_INNER_HEIGHT = STAT_BAR_HEIGHT - STAT_BAR_FILL_OFFSET * 2;
   private static final int STAT_ICON_X = STAT_BAR_X + STAT_BAR_WIDTH + 2;
   private static final int STAT_VALUE_X = STAT_ICON_X + 11;
   private static final int STAT_VALUE_MAX_WIDTH = 12;
   private static final float STAT_VALUE_SCALE = 0.75F;
   private static final int EQUIP_X = 160;
   private static final int EQUIP_SLOT_GAP = 18;
   private static final int ARMOR_Y = 2;
   private static final int SPELL_Y = 22;
   private static final int SLOT_SIZE = 16;
   private static final int TEXT_DARK = 0xFF35220F;
   private static final int TEXT_TITLE = 0xFFFBF1D8;
   private static final int TITLE_MASK_TOP = 2;
   private static final int TITLE_MASK_HEIGHT = 16;
   private static final int TITLE_MASK_MIN_WIDTH = 84;
   private static final int TITLE_MASK_PADDING = 32;
   private static final int SLOT_BORDER = 0xFF6E4E2C;
   private static final int SLOT_FILL = 0xFF8A6539;
   private static final int SLOT_HIGHLIGHT = 0xFFC9A26B;
   private static final int ROW_FILL = 0xFFA67C4E;
   private static final int ROW_SHADOW = 0xFF6E4E2C;
   private static final int ROW_HIGHLIGHT = 0xFFDCBC8C;

   private final InteractionHand hand;
   private int leftPos;
   private int topPos;
   private List<String> previewKeys = List.of();
   private final List<TamableFairyEntity> previews = new ArrayList<>();
   @Nullable
   private Component healthTooltip;

   public FairyBoxScreen(InteractionHand hand) {
      super(Component.translatable("gui.fairy_spellbook.fairy_box"));
      this.hand = hand;
   }

   public static void open(InteractionHand hand) {
      Minecraft.getInstance().setScreen(new FairyBoxScreen(hand));
   }

   protected void init() {
      super.init();
      this.leftPos = (this.width - PANEL_WIDTH) / 2;
      this.topPos = (this.height - PANEL_HEIGHT) / 2;
   }

   private ItemStack boxStack() {
      return this.minecraft == null || this.minecraft.player == null ? ItemStack.EMPTY : this.minecraft.player.getItemInHand(this.hand);
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      ItemStack stack = this.boxStack();
      if (!(stack.getItem() instanceof FairyBoxItem)) {
         this.onClose();
         return;
      }

      int x = this.leftPos;
      int y = this.topPos;
      graphics.blit(TEXTURE, x, y, 0.0F, 0.0F, PANEL_WIDTH, PANEL_HEIGHT, PANEL_WIDTH, PANEL_HEIGHT);
      this.drawTitleMask(graphics, x + PANEL_WIDTH / 2, y + TITLE_MASK_TOP);
      this.drawCenteredWithShadow(graphics, this.title, x + PANEL_WIDTH / 2, y + TITLE_Y, TEXT_TITLE);
      List<CompoundTag> entries = FairyBoxData.snapshot(stack);
      this.ensurePreviews(entries);
      long gameTime = this.minecraft.level == null ? 0L : this.minecraft.level.getGameTime();
      if (entries.isEmpty()) {
         this.drawCentered(
            graphics,
            Component.translatable("gui.fairy_spellbook.box_empty"),
            x + PANEL_WIDTH / 2,
            y + PANEL_HEIGHT / 2 - 6,
            TEXT_DARK
         );
      }

      int rowCount = Math.min(entries.size(), FairyBoxData.MAX_FAIRIES);
      this.healthTooltip = null;
      for (int i = 0; i < rowCount; i++) {
         this.renderRow(graphics, entries.get(i), i, rowCount, gameTime, mouseX, mouseY);
      }

      this.drawCentered(
         graphics,
         Component.translatable("gui.fairy_spellbook.box_hint"),
         x + PANEL_WIDTH / 2,
         y + PANEL_HEIGHT - 14,
         TEXT_DARK
      );
      super.render(graphics, mouseX, mouseY, partialTick);
      if (this.healthTooltip != null) {
         graphics.renderTooltip(this.font, this.healthTooltip, mouseX, mouseY);
      }
   }

   private void renderRow(GuiGraphics graphics, CompoundTag entry, int index, int rowCount, long gameTime, int mouseX, int mouseY) {
      int rowX = this.leftPos + ROW_X;
      int rowY = this.topPos + ROW_Y + index * ROW_HEIGHT;
      this.drawRowBackground(graphics, rowX, rowY);
      // 鼠标悬停在这只妖精上时高亮一圈，提示可以点击打开她的界面
      boolean hovered = this.isOverOpenArea(mouseX, mouseY, rowX, rowY);
      if (hovered) {
         graphics.fill(rowX + 1, rowY + 1, rowX + MOVE_BUTTON_X, rowY + ROW_INNER_HEIGHT - 1, 0x26FFF4C8);
      }
      graphics.drawString(this.font, String.valueOf(index + 1), rowX + 4, rowY + 5, hovered ? 0xFFFBF1D8 : TEXT_DARK, false);
      TamableFairyEntity preview = index < this.previews.size() ? this.previews.get(index) : null;
      if (preview != null) {
         // 动画按游戏刻推进，和世界里一样是每秒 20 刻，不再跟着屏幕刷新率加速。
         preview.tickCount = (int)gameTime;
         InventoryScreen.renderEntityInInventoryFollowsAngle(
            graphics, rowX + MODEL_X, rowY + MODEL_Y, MODEL_SCALE, 0.0F, 0.0F, preview
         );
      }

      String name = FairyBoxData.name(entry);
      drawFairyName(graphics, this.font, this.font.plainSubstrByWidth(name, NAME_WIDTH),
         rowX + NAME_X, rowY + NAME_Y, FairyBoxData.hasCustomName(entry), TEXT_DARK);
      float current = FairyBoxData.currentHealth(entry, gameTime);
      float max = FairyBoxData.maxHealth(entry);
      if (max <= 0.0F) {
         max = 20.0F;
         current = 0.0F;
      }

      float ratio = Math.max(0.0F, Math.min(1.0F, current / max));
      int barX = rowX + STAT_BAR_X;
      int barY = rowY + STAT_BAR_Y;
      this.drawStatBar(graphics, barX, barY, ratio);
      // 先铺黑色心形底，再盖红色心形，和女仆妖精界面一模一样
      this.drawIcon(graphics, barX, barY, HEART_CONTAINER_U, HEART_ICON_V);
      this.drawIconAndValue(graphics, barX, barY, HEART_ICON_U, HEART_ICON_V, Math.round(current));
      if (this.isOverHealth(mouseX, mouseY, barX, barY)) {
         this.healthTooltip = Component.translatable("tooltip.fairy_spellbook.health", Math.round(current), Math.round(max));
      }

      // 上面一行是盔甲：头盔、胸甲、护腿、靴子。
      ItemStack[] armor = FairyBoxData.armorForDisplay(entry);
      for (int slot = 0; slot < armor.length; slot++) {
         this.renderSlot(graphics, rowX + EQUIP_X + slot * EQUIP_SLOT_GAP, rowY + ARMOR_Y, armor[slot]);
      }

      // 下面一行是 6 个法术卷轴槽位。
      ItemStack[] spells = FairyBoxData.spells(entry);
      for (int slot = 0; slot < spells.length; slot++) {
         this.renderSlot(graphics, rowX + EQUIP_X + slot * EQUIP_SLOT_GAP, rowY + SPELL_Y, spells[slot]);
      }

      boolean canMoveUp = index > 0;
      boolean canMoveDown = index < rowCount - 1;
      this.renderMoveButton(
         graphics, rowX + MOVE_BUTTON_X, rowY + MOVE_UP_Y, Component.translatable("gui.fairy_spellbook.box_move_up"),
         canMoveUp, mouseX, mouseY
      );
      this.renderMoveButton(
         graphics, rowX + MOVE_BUTTON_X, rowY + MOVE_DOWN_Y, Component.translatable("gui.fairy_spellbook.box_move_down"),
         canMoveDown, mouseX, mouseY
      );
   }

   /** 车万女仆风格的状态条：先画空槽贴图，再按比例把对应的五行渐变填进槽里（和女仆妖精界面一致）。 */
   private void drawStatBar(GuiGraphics graphics, int left, int top, float ratio) {
      graphics.blit(STAT_BAR, left, top, 0.0F, 0.0F, STAT_BAR_WIDTH, STAT_BAR_HEIGHT, STAT_BAR_WIDTH, STAT_BAR_HEIGHT);
      int fillWidth = Math.round(ratio * (float)STAT_BAR_INNER_WIDTH);
      if (fillWidth > 0) {
         graphics.blit(
            STAT_HEALTH_FILL,
            left + STAT_BAR_FILL_OFFSET,
            top + STAT_BAR_FILL_OFFSET,
            0.0F,
            0.0F,
            fillWidth,
            STAT_BAR_INNER_HEIGHT,
            STAT_BAR_INNER_WIDTH,
            STAT_BAR_INNER_HEIGHT
         );
      }
   }

   /** 只画原版图标本体（心形），不画数值。 */
   private void drawIcon(GuiGraphics graphics, int barX, int barY, int iconU, int iconV) {
      int iconX = barX + STAT_ICON_X - STAT_BAR_X;
      int iconY = barY + (STAT_BAR_HEIGHT - ORIGINAL_ICON_SIZE) / 2;
      graphics.blit(
         ORIGINAL_ICONS,
         iconX,
         iconY,
         (float)iconU,
         (float)iconV,
         ORIGINAL_ICON_SIZE,
         ORIGINAL_ICON_SIZE,
         ORIGINAL_ICONS_SIZE,
         ORIGINAL_ICONS_SIZE
      );
   }

   /** 状态条右边的原版心形和当前生命值，数值太长时自动缩小。 */
   private void drawIconAndValue(GuiGraphics graphics, int barX, int barY, int iconU, int iconV, int value) {
      this.drawIcon(graphics, barX, barY, iconU, iconV);
      String text = String.valueOf(value);
      int textWidth = this.font.width(text);
      float scale = STAT_VALUE_SCALE;
      if ((float)textWidth * scale > (float)STAT_VALUE_MAX_WIDTH) {
         scale = (float)STAT_VALUE_MAX_WIDTH / (float)Math.max(1, textWidth);
      }

      graphics.pose().pushPose();
      graphics.pose()
         .translate(
            (float)(barX + STAT_VALUE_X - STAT_BAR_X),
            (float)barY + (float)(STAT_BAR_HEIGHT - this.font.lineHeight * scale) / 2.0F,
            0.0F
         );
      graphics.pose().scale(scale, scale, 1.0F);
      graphics.drawString(this.font, text, 0, 0, TEXT_DARK, false);
      graphics.pose().popPose();
   }

   private boolean isOverOpenArea(double mouseX, double mouseY, int rowX, int rowY) {
      return mouseX >= rowX && mouseX < rowX + MOVE_BUTTON_X && mouseY >= rowY && mouseY < rowY + ROW_INNER_HEIGHT;
   }

   private boolean isOverHealth(double mouseX, double mouseY, int barX, int barY) {
      return mouseX >= barX && mouseX < barX + STAT_BAR_WIDTH + 14 && mouseY >= barY && mouseY < barY + STAT_BAR_HEIGHT;
   }

   static void drawFairyName(GuiGraphics graphics, Font font, String name, int x, int y, boolean customName, int defaultColor) {
      graphics.drawString(font, name, x, y, customName ? 0xFF000000 : defaultColor, false);
   }

   private void drawRowBackground(GuiGraphics graphics, int rowX, int rowY) {
      graphics.fill(rowX, rowY, rowX + ROW_WIDTH, rowY + ROW_INNER_HEIGHT, ROW_FILL);
      graphics.fill(rowX, rowY, rowX + ROW_WIDTH, rowY + 1, ROW_SHADOW);
      graphics.fill(rowX, rowY, rowX + 1, rowY + ROW_INNER_HEIGHT, ROW_SHADOW);
      graphics.fill(rowX, rowY + ROW_INNER_HEIGHT - 1, rowX + ROW_WIDTH, rowY + ROW_INNER_HEIGHT, ROW_HIGHLIGHT);
      graphics.fill(rowX + ROW_WIDTH - 1, rowY, rowX + ROW_WIDTH, rowY + ROW_INNER_HEIGHT, ROW_HIGHLIGHT);
   }

   private void renderSlot(GuiGraphics graphics, int x, int y, @Nullable ItemStack stack) {
      graphics.fill(x, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_FILL);
      graphics.fill(x, y, x + SLOT_SIZE, y + 1, SLOT_BORDER);
      graphics.fill(x, y, x + 1, y + SLOT_SIZE, SLOT_BORDER);
      graphics.fill(x, y + SLOT_SIZE - 1, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_HIGHLIGHT);
      graphics.fill(x + SLOT_SIZE - 1, y, x + SLOT_SIZE, y + SLOT_SIZE, SLOT_HIGHLIGHT);
      if (stack != null && !stack.isEmpty()) {
         graphics.renderItem(stack, x, y);
      }
   }

   private void renderMoveButton(GuiGraphics graphics, int x, int y, Component label, boolean enabled, int mouseX, int mouseY) {
      boolean hovered = enabled && mouseX >= x && mouseX < x + MOVE_BUTTON_WIDTH && mouseY >= y && mouseY < y + MOVE_BUTTON_HEIGHT;
      int border = enabled ? 0xFF5A3C1E : 0xFF8A7A62;
      int fill = enabled ? (hovered ? 0xFFC89A5E : 0xFFA87C48) : 0xFFB0A084;
      int highlight = enabled ? (hovered ? 0xFFE8CE9A : 0xFFD2AA74) : 0xFFC8BCA2;
      int shadow = enabled ? 0xFF7A5630 : 0xFF8A7E68;
      int text = enabled ? (hovered ? 0xFF2A1A08 : TEXT_DARK) : 0xFF7A6E58;
      graphics.fill(x, y, x + MOVE_BUTTON_WIDTH, y + MOVE_BUTTON_HEIGHT, border);
      graphics.fill(x + 1, y + 1, x + MOVE_BUTTON_WIDTH - 1, y + MOVE_BUTTON_HEIGHT - 1, fill);
      graphics.fill(x + 1, y + 1, x + MOVE_BUTTON_WIDTH - 1, y + 2, highlight);
      graphics.fill(x + 1, y + 1, x + 2, y + MOVE_BUTTON_HEIGHT - 1, highlight);
      graphics.fill(x + 1, y + MOVE_BUTTON_HEIGHT - 2, x + MOVE_BUTTON_WIDTH - 1, y + MOVE_BUTTON_HEIGHT - 1, shadow);
      graphics.fill(x + MOVE_BUTTON_WIDTH - 2, y + 1, x + MOVE_BUTTON_WIDTH - 1, y + MOVE_BUTTON_HEIGHT - 1, shadow);
      this.drawCentered(graphics, label, x + MOVE_BUTTON_WIDTH / 2, y + 3, text);
   }

   private void drawCentered(GuiGraphics graphics, Component text, int centerX, int y, int color) {
      graphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, false);
   }

   private void drawCenteredWithShadow(GuiGraphics graphics, Component text, int centerX, int y, int color) {
      graphics.drawString(this.font, text, centerX - this.font.width(text) / 2, y, color, true);
   }

   /** 标题后面垫一块深色蒙版，木纹上也能看清“妖精之匣”几个字。 */
   private void drawTitleMask(GuiGraphics graphics, int centerX, int top) {
      int width = Math.max(TITLE_MASK_MIN_WIDTH, this.font.width(this.title) + TITLE_MASK_PADDING);
      int left = centerX - width / 2;
      int right = centerX + width / 2;
      int bottom = top + TITLE_MASK_HEIGHT;
      // 外圈深色描边
      graphics.fill(left, top, right, bottom, 0xFF3A2412);
      // 里面半透明的深褐蒙版，隐约透出一点木纹
      graphics.fill(left + 1, top + 1, right - 1, bottom - 1, 0xB82F1E0F);
      // 上下各压一条细亮边，看着像嵌在木头里的小牌子
      graphics.fill(left + 1, top + 1, right - 1, top + 2, 0xCC8A6539);
      graphics.fill(left + 1, bottom - 2, right - 1, bottom - 1, 0xCC241508);
      // 左右两端各点一颗小星点
      graphics.fill(left + 4, top + 7, left + 6, top + 9, 0xFFE8CE9A);
      graphics.fill(right - 6, top + 7, right - 4, top + 9, 0xFFE8CE9A);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      ItemStack stack = this.boxStack();
      if (stack.getItem() instanceof FairyBoxItem) {
         List<CompoundTag> entries = FairyBoxData.snapshot(stack);
         int rowCount = Math.min(entries.size(), FairyBoxData.MAX_FAIRIES);

         for (int i = 0; i < rowCount; i++) {
            int rowX = this.leftPos + ROW_X + MOVE_BUTTON_X;
            int rowY = this.topPos + ROW_Y + i * ROW_HEIGHT;
            if (this.isOver(mouseX, mouseY, rowX, rowY + MOVE_UP_Y) && i > 0) {
               this.sendMove(i, -1);
               return true;
            }

            if (this.isOver(mouseX, mouseY, rowX, rowY + MOVE_DOWN_Y) && i < rowCount - 1) {
               this.sendMove(i, 1);
               return true;
            }
         }

         // 点击某只妖精（左侧的模型、名字或血条区域）直接打开她的女仆妖精界面
         for (int i = 0; i < rowCount; i++) {
            int rowX = this.leftPos + ROW_X;
            int rowY = this.topPos + ROW_Y + i * ROW_HEIGHT;
            if (this.isOverOpenArea(mouseX, mouseY, rowX, rowY)) {
               this.sendOpen(i);
               return true;
            }
         }
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   private boolean isOver(double mouseX, double mouseY, int x, int y) {
      return mouseX >= x && mouseX < x + MOVE_BUTTON_WIDTH && mouseY >= y && mouseY < y + MOVE_BUTTON_HEIGHT;
   }

   private void sendMove(int index, int direction) {
      int handId = this.hand == InteractionHand.MAIN_HAND ? 0 : 1;
      ModNetwork.CHANNEL.sendToServer(new FairyBoxMovePacket(handId, index, direction));
   }

   private void sendOpen(int index) {
      int handId = this.hand == InteractionHand.MAIN_HAND ? 0 : 1;
      ModNetwork.CHANNEL.sendToServer(new FairyBoxOpenPacket(handId, index));
   }

   private void ensurePreviews(List<CompoundTag> entries) {
      List<String> keys = new ArrayList<>();

      for (CompoundTag entry : entries) {
         CompoundTag data = FairyBoxData.getFairyData(entry);
         keys.add(data.hasUUID("UUID") ? data.getUUID("UUID").toString() : Integer.toHexString(data.toString().hashCode()));
      }

      if (keys.equals(this.previewKeys)) {
         return;
      }

      this.previewKeys = keys;
      this.previews.clear();

      for (CompoundTag entry : entries) {
         @Nullable
         TamableFairyEntity fairy = FairyBoxData.createFairy(entry, this.minecraft.level);
         this.previews.add(fairy);
      }
   }

   public boolean isPauseScreen() {
      return false;
   }
}
