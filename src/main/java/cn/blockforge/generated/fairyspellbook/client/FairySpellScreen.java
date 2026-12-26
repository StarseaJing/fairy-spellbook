package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import cn.blockforge.generated.fairyspellbook.network.FairySettingPacket;
import cn.blockforge.generated.fairyspellbook.network.FairyNamePacket;
import cn.blockforge.generated.fairyspellbook.network.ModNetwork;
import cn.blockforge.generated.fairyspellbook.network.SlotModePacket;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class FairySpellScreen extends AbstractContainerScreen<FairySpellMenu> {
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/fairy_spell.png");
   private static final ResourceLocation EMPTY_SCROLL_SLOT = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/empty_scroll_slot.png");
   // 车万女仆风格的血条/盔甲条美术，再配上原版的心形和盔甲图标
   private static final ResourceLocation STAT_BAR = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/stat_bar.png");
   private static final ResourceLocation STAT_HEALTH_FILL = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/stat_health_fill.png");
   private static final ResourceLocation STAT_ARMOR_FILL = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/gui/stat_armor_fill.png");
   private static final ResourceLocation ORIGINAL_ICONS = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/gui/icons.png");
   private static final int ORIGINAL_ICON_SIZE = 9;
   // 原版心形要先画黑色底图（16,0），再叠上红色心形（52,0），才是熟悉的红心图标
   private static final int HEART_CONTAINER_U = 16;
   private static final int HEART_ICON_U = 52;
   private static final int HEART_ICON_V = 0;
   private static final int ARMOR_ICON_U = 34;
   private static final int ARMOR_ICON_V = 9;
   private static final int ORIGINAL_ICONS_SIZE = 256;
   private static final int COOLDOWN_OVERLAY_COLOR = 0x99000000;
   private static final float MODE_TEXT_SCALE = 0.75F;
   private static final int TEXTURE_WIDTH = 208;
   private static final int TEXTURE_HEIGHT = 222;
   // 模式按钮框正好是贴图上的 24x11 按钮，和卷轴槽居中对齐
   private static final int MODE_BUTTON_WIDTH = 24;
   private static final int MODE_BUTTON_HEIGHT = 11;
   private static final int MODE_BUTTON_X = 24;
   private static final int MODE_BUTTON_Y_FIRST_ROW = 46;
   private static final int MODE_BUTTON_Y_SECOND_ROW = 82;
   private static final int MODE_BUTTON_COLUMN_GAP = 28;
   private static final int SETTING_LABEL_X = 100;
   private static final int SETTING_FIELD_X = 148;
   private static final int SETTING_FIELD_WIDTH = 22;
   private static final int SETTING_FIELD_HEIGHT = 10;
   // 右侧四行文字统一行距 12：行动模式、游荡半径、主动攻击、弹幕攻击
   private static final int SETTING_ROW_SPACING = 12;
   // 三行设置整体下移，最后一行（弹幕攻击）与护甲值条所在行对齐（护甲值条 y=109）
   private static final int ACTION_MODE_Y = 73;
   private static final int WANDER_ROW_Y = ACTION_MODE_Y + SETTING_ROW_SPACING;
   private static final int AUTO_ATTACK_ROW_Y = WANDER_ROW_Y + SETTING_ROW_SPACING;
   private static final int BARRAGE_ROW_Y = AUTO_ATTACK_ROW_Y + SETTING_ROW_SPACING;
   private static final int NAME_LABEL_Y = 8;
   private static final int NAME_ICON_X = 10;
   private static final int NAME_ICON_Y = 4;
   private static final int NAME_ICON_SIZE = 16;
   private static final int NAME_BOX_X = 32;
   private static final int NAME_BOX_Y = 7;
   private static final int NAME_BOX_WIDTH = 84;
   private static final int NAME_BOX_HEIGHT = 10;
   // 血条和护甲条：左缘与卷轴槽的左边框对齐（x=28），条的右边依次是原版图标和当前数值
   private static final int STAT_BAR_X = 28;
   private static final int STAT_BAR_WIDTH = 43;
   private static final int STAT_BAR_HEIGHT = 9;
   private static final int HEALTH_BAR_Y = 97;
   private static final int ARMOR_BAR_Y = 109;
   private static final int STAT_ICON_X = 73;
   private static final int STAT_VALUE_X = 84;
   private static final int STAT_VALUE_MAX_WIDTH = 12;
   private static final float STAT_VALUE_SCALE = 0.75F;
   private static final int STAT_BAR_FILL_OFFSET = 2;
   private static final int STAT_BAR_INNER_WIDTH = STAT_BAR_WIDTH - STAT_BAR_FILL_OFFSET * 2;
   private static final int STAT_BAR_INNER_HEIGHT = STAT_BAR_HEIGHT - STAT_BAR_FILL_OFFSET * 2;
   // 战斗/辅助两个标签分别贴在上下两行法术卷轴槽的左侧，右对齐到槽位边框前
   private static final int CATEGORY_LABEL_RIGHT = 22;
   private static final int CATEGORY_LABEL_MAX_WIDTH = 22;
   private static final int COMBAT_ROW_Y = 27;
   private static final int SUPPORT_ROW_Y = 63;
   private final List<FairySpellScreen.ModeButton> modeButtons = new ArrayList<>();
   private FairySpellScreen.RadiusBox wanderBox;
   private FairySpellScreen.NameBox nameBox;
   private FairySpellScreen.ToggleSwitch autoAttackButton;
   private FairySpellScreen.ToggleSwitch barrageButton;
   private int settingFieldX = SETTING_FIELD_X;

   public FairySpellScreen(FairySpellMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);
      this.imageWidth = TEXTURE_WIDTH;
      this.imageHeight = TEXTURE_HEIGHT;
      this.inventoryLabelX = 24;
      this.inventoryLabelY = 130;
      this.titleLabelY = 6;
   }

   protected void init() {
      super.init();
      this.modeButtons.clear();
      this.nameBox = new FairySpellScreen.NameBox(
         this.font, this.leftPos + NAME_BOX_X, this.topPos + NAME_BOX_Y, NAME_BOX_WIDTH, NAME_BOX_HEIGHT
      );
      this.nameBox.setValue(((FairySpellMenu)this.menu).getFairyName());
      this.nameBox.setVisible(false);
      this.addRenderableWidget(this.nameBox);
      this.addRenderableWidget(new FairySpellScreen.NameButton(this.leftPos + NAME_ICON_X, this.topPos + NAME_ICON_Y, this));

      for (int slot = 0; slot < 6; slot++) {
         boolean combat = slot < 4;
         int column = combat ? slot : slot - 4;
         int x = this.leftPos + MODE_BUTTON_X + column * MODE_BUTTON_COLUMN_GAP;
         int y = this.topPos + (combat ? MODE_BUTTON_Y_FIRST_ROW : MODE_BUTTON_Y_SECOND_ROW);
         FairySpellScreen.ModeButton button = new FairySpellScreen.ModeButton(x, y, slot, this);
         this.modeButtons.add(button);
         this.addRenderableWidget(button);
      }

      this.settingFieldX = SETTING_FIELD_X;
      this.wanderBox = new FairySpellScreen.RadiusBox(
         this.font, this.leftPos + this.settingFieldX, this.topPos + WANDER_ROW_Y, SETTING_FIELD_WIDTH, SETTING_FIELD_HEIGHT
      );
      this.wanderBox.setValue(String.valueOf(((FairySpellMenu)this.menu).getWanderRadius()));
      this.wanderBox.setFilter(text -> text.matches("\\d{0,2}"));
      this.addRenderableWidget(this.wanderBox);
      this.autoAttackButton = new FairySpellScreen.ToggleSwitch(
         this.leftPos + this.settingFieldX, this.topPos + AUTO_ATTACK_ROW_Y, false, this
      );
      this.addRenderableWidget(this.autoAttackButton);
      this.barrageButton = new FairySpellScreen.ToggleSwitch(
         this.leftPos + this.settingFieldX, this.topPos + BARRAGE_ROW_Y, true, this
      );
      this.addRenderableWidget(this.barrageButton);
   }

   private void cycleMode(int slot) {
      int next = (((FairySpellMenu)this.menu).getSlotMode(slot) + 1) % FairyState.modeCount(slot);
      ((FairySpellMenu)this.menu).setSlotMode(slot, next);
      ModNetwork.CHANNEL.sendToServer(new SlotModePacket(slot, next));

      for (FairySpellScreen.ModeButton button : this.modeButtons) {
         if (button.slot == slot) {
            button.refresh();
         }
      }
   }

   private void onToggleAutoAttack() {
      boolean next = !((FairySpellMenu)this.menu).isAutoAttack();
      ((FairySpellMenu)this.menu).setAutoAttack(next);
      ModNetwork.CHANNEL.sendToServer(new FairySettingPacket(FairySettingPacket.SETTING_AUTO_ATTACK, next ? 1 : 0));
      if (this.autoAttackButton != null) {
         this.autoAttackButton.refresh();
      }
   }

   private void onToggleBarrage() {
      boolean next = !((FairySpellMenu)this.menu).isBarrageAttack();
      ((FairySpellMenu)this.menu).setBarrageAttack(next);
      ModNetwork.CHANNEL.sendToServer(new FairySettingPacket(FairySettingPacket.SETTING_BARRAGE_ATTACK, next ? 1 : 0));
      if (this.barrageButton != null) {
         this.barrageButton.refresh();
      }
   }

   private void applyWanderRadius() {
      if (this.wanderBox != null) {
         int value;
         try {
            value = Integer.parseInt(this.wanderBox.getValue().trim());
         } catch (NumberFormatException var3) {
            value = ((FairySpellMenu)this.menu).getWanderRadius();
         }

         value = Math.max(4, Math.min(64, value));
         this.wanderBox.setValue(String.valueOf(value));
         if (value != ((FairySpellMenu)this.menu).getWanderRadius()) {
            ((FairySpellMenu)this.menu).setWanderRadius(value);
            ModNetwork.CHANNEL.sendToServer(new FairySettingPacket(FairySettingPacket.SETTING_WANDER_RADIUS, value));
         }
      }
   }

   private void startNameEdit() {
      if (this.nameBox != null) {
         this.nameBox.setValue(((FairySpellMenu)this.menu).getFairyName());
         this.nameBox.setVisible(true);
         this.nameBox.setFocused(true);
         this.setFocused(this.nameBox);
         this.nameBox.moveCursorToEnd();
         this.nameBox.setHighlightPos(0);
      }
   }

   private void applyName() {
      if (this.nameBox != null && this.nameBox.isVisible()) {
         String value = this.nameBox.getValue().trim();
         if (value.length() > 32) {
            value = value.substring(0, 32);
         }

         this.nameBox.setValue(value);
         this.nameBox.setVisible(false);
         this.nameBox.setFocused(false);
         if (!value.equals(((FairySpellMenu)this.menu).getFairyName())) {
            ((FairySpellMenu)this.menu).setFairyName(value);
            ModNetwork.CHANNEL.sendToServer(new FairyNamePacket(value));
         }
      }
   }

   private boolean isEditingRadius() {
      return this.wanderBox != null && this.wanderBox.isFocused();
   }

   private boolean isEditingName() {
      return this.nameBox != null && this.nameBox.isFocused();
   }

   private boolean isOverSettingRow(double mouseX, double mouseY, int rowY) {
      int left = this.leftPos + SETTING_LABEL_X - 1;
      int right = this.leftPos + this.settingFieldX + SETTING_FIELD_WIDTH;
      int top = this.topPos + rowY - 1;
      int bottom = top + SETTING_FIELD_HEIGHT + 2;
      return mouseX >= (double)left && mouseX < (double)right && mouseY >= (double)top && mouseY < (double)bottom;
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (this.wanderBox != null && this.wanderBox.isFocused() && !this.wanderBox.isMouseOver(mouseX, mouseY)) {
         this.applyWanderRadius();
         this.wanderBox.setFocused(false);
      }

      if (this.nameBox != null && this.nameBox.isVisible() && this.nameBox.isFocused() && !this.nameBox.isMouseOver(mouseX, mouseY)) {
         this.applyName();
      }

      boolean clicked = super.mouseClicked(mouseX, mouseY, button);
      if (this.nameBox != null && this.nameBox.isVisible() && !this.nameBox.isFocused()) {
         this.setFocused(this.nameBox);
         this.nameBox.setFocused(true);
      }

      return clicked;
   }

   public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.wanderBox != null && this.wanderBox.isFocused()) {
         if (keyCode == 257 || keyCode == 335) {
            this.applyWanderRadius();
            this.wanderBox.setFocused(false);
            this.setFocused(null);
            return true;
         }

         if (keyCode == 258) {
            this.applyWanderRadius();
            this.wanderBox.setFocused(false);
            return true;
         }

         if (keyCode != 256) {
            this.wanderBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
         }
      }

      if (this.nameBox != null && this.nameBox.isFocused()) {
         if (keyCode == 257 || keyCode == 335) {
            this.applyName();
            this.nameBox.setFocused(false);
            this.setFocused(null);
            return true;
         }

         if (keyCode == 258) {
            this.applyName();
            this.nameBox.setFocused(false);
            return true;
         }

         if (keyCode != 256) {
            this.nameBox.keyPressed(keyCode, scanCode, modifiers);
            return true;
         }
      }

      return super.keyPressed(keyCode, scanCode, modifiers);
   }

   public void onClose() {
      this.applyWanderRadius();
      this.applyName();
      super.onClose();
   }

   public void removed() {
      this.applyWanderRadius();
      this.applyName();
      super.removed();
   }

   public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
      this.renderBackground(graphics);
      super.render(graphics, mouseX, mouseY, partialTick);
      this.renderCooldownOverlays(graphics);
      int labelColor = 4210752;
      graphics.drawString(
         this.font, Component.translatable("gui.fairy_spellbook.wander_radius"), this.leftPos + SETTING_LABEL_X, this.topPos + WANDER_ROW_Y + 1, labelColor, false
      );
      graphics.drawString(
         this.font, Component.translatable("gui.fairy_spellbook.auto_attack"), this.leftPos + SETTING_LABEL_X, this.topPos + AUTO_ATTACK_ROW_Y + 1, labelColor, false
      );
      graphics.drawString(
         this.font, Component.translatable("gui.fairy_spellbook.barrage_attack"), this.leftPos + SETTING_LABEL_X, this.topPos + BARRAGE_ROW_Y + 1, labelColor, false
      );
      this.renderActionMode(graphics, labelColor);
      this.renderStatBars(graphics, labelColor);
      if (!this.isEditingRadius() && this.isOverSettingRow((double)mouseX, (double)mouseY, WANDER_ROW_Y)) {
         graphics.renderTooltip(this.font, Component.translatable("tooltip.fairy_spellbook.wander_radius"), mouseX, mouseY);
      } else if (this.isOverSettingRow((double)mouseX, (double)mouseY, AUTO_ATTACK_ROW_Y)) {
         graphics.renderTooltip(this.font, Component.translatable("tooltip.fairy_spellbook.auto_attack"), mouseX, mouseY);
      } else if (this.isOverSettingRow((double)mouseX, (double)mouseY, BARRAGE_ROW_Y)) {
         graphics.renderTooltip(this.font, Component.translatable("tooltip.fairy_spellbook.barrage_attack"), mouseX, mouseY);
      } else {
         for (FairySpellScreen.ModeButton button : this.modeButtons) {
            if (button.isMouseOver((double)mouseX, (double)mouseY)) {
               graphics.renderTooltip(
                  this.font,
                  Component.translatable(
                     "tooltip.fairy_spellbook.mode." + FairyState.modeName(button.slot, ((FairySpellMenu)this.menu).getSlotMode(button.slot))
                  ),
                  mouseX,
                  mouseY
               );
               return;
            }
         }

         this.renderTooltip(graphics, mouseX, mouseY);
      }
   }

   protected void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
      if (!this.isOverSettingRow((double)mouseX, (double)mouseY, WANDER_ROW_Y)
         && !this.isOverSettingRow((double)mouseX, (double)mouseY, AUTO_ATTACK_ROW_Y)
         && !this.isOverSettingRow((double)mouseX, (double)mouseY, BARRAGE_ROW_Y)) {
         for (FairySpellScreen.ModeButton button : this.modeButtons) {
            if (button.isMouseOver((double)mouseX, (double)mouseY)) {
               return;
            }
         }

         super.renderTooltip(graphics, mouseX, mouseY);
      }
   }

   protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
      int x = (this.width - this.imageWidth) / 2;
      int y = (this.height - this.imageHeight) / 2;
      graphics.blit(TEXTURE, x, y, 0.0F, 0.0F, this.imageWidth, this.imageHeight, TEXTURE_WIDTH, TEXTURE_HEIGHT);
      // 空着的法术卷轴槽位画上只有描边的卷轴花纹，一眼看出这里放卷轴
      for (int i = 0; i < FairySpellMenu.SPELL_SLOTS; i++) {
         Slot slot = (Slot)this.menu.slots.get(i);
         if (!slot.hasItem()) {
            graphics.blit(EMPTY_SCROLL_SLOT, x + slot.x, y + slot.y, 0.0F, 0.0F, 16, 16, 16, 16);
         }
      }
   }

   protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
      int labelColor = 4210752;
      graphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, labelColor, false);
      this.drawCategoryLabel(graphics, Component.translatable("gui.fairy_spellbook.combat_category"), COMBAT_ROW_Y, labelColor);
      this.drawCategoryLabel(graphics, Component.translatable("gui.fairy_spellbook.support_category"), SUPPORT_ROW_Y, labelColor);
      if (this.nameBox == null || !this.nameBox.isVisible()) {
         String customName = ((FairySpellMenu)this.menu).getFairyName();
         Component shownTitle = customName != null && !customName.isEmpty() ? Component.literal(customName) : this.title;
         int titleWidth = this.font.width(shownTitle);
         graphics.drawString(this.font, shownTitle, (this.imageWidth - titleWidth) / 2, NAME_LABEL_Y, labelColor, false);
      }
   }

   /** 「行动模式」这一行：标签在左，当前模式的值和下面的输入框、开关左对齐。 */
   private void renderActionMode(GuiGraphics graphics, int color) {
      FairySpellMenu menu = (FairySpellMenu)this.menu;
      graphics.drawString(
         this.font,
         Component.translatable("gui.fairy_spellbook.action_mode"),
         this.leftPos + SETTING_LABEL_X,
         this.topPos + ACTION_MODE_Y + 1,
         color,
         false
      );
      graphics.drawString(
         this.font,
         Component.translatable(FairyState.behaviourTranslationKey(menu.getFairyBehaviour())),
         this.leftPos + this.settingFieldX,
         this.topPos + ACTION_MODE_Y + 1,
         color,
         false
      );
   }

   /** 在辅助法术槽下面画血条和护甲条，右边各带一个原版图标和当前数值。 */
   private void renderStatBars(GuiGraphics graphics, int color) {
      FairySpellMenu menu = (FairySpellMenu)this.menu;
      float maxHealth = menu.getFairyMaxHealth();
      float health = menu.getFairyHealth();
      if (maxHealth <= 0.0F) {
         maxHealth = 20.0F;
         health = 0.0F;
      }

      float healthRatio = Math.max(0.0F, Math.min(1.0F, health / maxHealth));
      this.drawStatBar(graphics, HEALTH_BAR_Y, healthRatio, STAT_HEALTH_FILL);
      // 先铺黑色心形底，再盖红色心形，免得心形变成黑块
      this.drawStatIcon(graphics, HEALTH_BAR_Y, HEART_CONTAINER_U, HEART_ICON_V);
      this.drawStatIconAndValue(graphics, HEALTH_BAR_Y, HEART_ICON_U, HEART_ICON_V, Math.round(health), color);
      float armor = Math.max(0.0F, menu.getFairyArmor());
      float armorRatio = Math.max(0.0F, Math.min(1.0F, armor / 20.0F));
      this.drawStatBar(graphics, ARMOR_BAR_Y, armorRatio, STAT_ARMOR_FILL);
      this.drawStatIconAndValue(graphics, ARMOR_BAR_Y, ARMOR_ICON_U, ARMOR_ICON_V, Math.round(armor), color);
   }

   /** 车万女仆风格的状态条：先画空槽贴图，再按比例把对应颜色的五行渐变填进槽里。 */
   private void drawStatBar(GuiGraphics graphics, int barY, float ratio, ResourceLocation fill) {
      int left = this.leftPos + STAT_BAR_X;
      int top = this.topPos + barY;
      graphics.blit(STAT_BAR, left, top, 0.0F, 0.0F, STAT_BAR_WIDTH, STAT_BAR_HEIGHT, STAT_BAR_WIDTH, STAT_BAR_HEIGHT);
      int fillWidth = Math.round(ratio * (float)STAT_BAR_INNER_WIDTH);
      if (fillWidth > 0) {
         graphics.blit(
            fill,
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

   /** 只画原版图标本体（心形或胸甲），不画数值。 */
   private void drawStatIcon(GuiGraphics graphics, int barY, int iconU, int iconV) {
      int iconX = this.leftPos + STAT_ICON_X;
      int iconY = this.topPos + barY + (STAT_BAR_HEIGHT - ORIGINAL_ICON_SIZE) / 2;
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

   /** 状态条右边的原版图标（心形/胸甲）和当前数值，数值太长时自动缩小以免压到右侧文字。 */
   private void drawStatIconAndValue(GuiGraphics graphics, int barY, int iconU, int iconV, int value, int color) {
      this.drawStatIcon(graphics, barY, iconU, iconV);
      String text = String.valueOf(value);
      int textWidth = this.font.width(text);
      float scale = STAT_VALUE_SCALE;
      if ((float)textWidth * scale > (float)STAT_VALUE_MAX_WIDTH) {
         scale = (float)STAT_VALUE_MAX_WIDTH / (float)Math.max(1, textWidth);
      }

      graphics.pose().pushPose();
      graphics.pose()
         .translate(
            (float)(this.leftPos + STAT_VALUE_X),
            (float)(this.topPos + barY) + (float)(STAT_BAR_HEIGHT - this.font.lineHeight * scale) / 2.0F,
            0.0F
         );
      graphics.pose().scale(scale, scale, 1.0F);
      graphics.drawString(this.font, text, 0, 0, color, false);
      graphics.pose().popPose();
   }

   /** 把“战斗”“辅助”竖着排在对应一行卷轴槽的左侧，太长时自动缩小以免压到槽位。 */
   private void drawCategoryLabel(GuiGraphics graphics, Component text, int rowY, int color) {
      int textWidth = this.font.width(text);
      float scale = textWidth > CATEGORY_LABEL_MAX_WIDTH ? (float)CATEGORY_LABEL_MAX_WIDTH / (float)textWidth : 1.0F;
      int scaledWidth = Math.round((float)textWidth * scale);
      int x = CATEGORY_LABEL_RIGHT - scaledWidth;
      int y = rowY + (16 - this.font.lineHeight) / 2;
      if (scale < 1.0F) {
         graphics.pose().pushPose();
         graphics.pose().translate((float)x, (float)y, 0.0F);
         graphics.pose().scale(scale, scale, 1.0F);
         graphics.drawString(this.font, text, 0, 0, color, false);
         graphics.pose().popPose();
      } else {
         graphics.drawString(this.font, text, x, y, color, false);
      }
   }

   private void renderCooldownOverlays(GuiGraphics graphics) {
      FairySpellMenu menu = (FairySpellMenu)this.menu;
      // 法术图标不画了，只留卷轴贴图；冷却遮罩要盖在卷轴图标上面，所以画到更高的层
      graphics.pose().pushPose();
      graphics.pose().translate(0.0F, 0.0F, 150.0F);

      for (int i = 0; i < 6; i++) {
         float cooldown = menu.getCooldownPercent(i);
         if (cooldown > 0.0F) {
            Slot slot = (Slot)this.menu.slots.get(i);
            int x = this.leftPos + slot.x;
            int y = this.topPos + slot.y;
            int pixels = Math.min(16, (int)(16.0F * cooldown + 0.999F));
            graphics.fill(x, y + 16 - pixels, x + 16, y + 16, COOLDOWN_OVERLAY_COLOR);
         }
      }

      graphics.pose().popPose();
   }

   private static final class NameButton extends Button {
      private NameButton(int x, int y, FairySpellScreen screen) {
         super(x, y, NAME_ICON_SIZE, NAME_ICON_SIZE, Component.empty(), button -> screen.startNameEdit(), DEFAULT_NARRATION);
      }

      protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         if (this.isHoveredOrFocused()) {
            graphics.fill(x, y, x + this.width, y + this.height, 1442840575);
         }

         graphics.renderItem(new ItemStack(Items.NAME_TAG), x, y);
      }
   }

   private static final class ModeButton extends Button {
      private final int slot;
      private final FairySpellScreen screen;

      private ModeButton(int x, int y, int slot, FairySpellScreen screen) {
         super(x, y, MODE_BUTTON_WIDTH, MODE_BUTTON_HEIGHT, Component.empty(), button -> screen.cycleMode(slot), DEFAULT_NARRATION);
         this.slot = slot;
         this.screen = screen;
         this.refresh();
      }

      private void refresh() {
         this.setMessage(Component.translatable(FairyState.modeTranslationKey(this.slot, ((FairySpellMenu)this.screen.menu).getSlotMode(this.slot))));
      }

      protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         if (this.isHoveredOrFocused()) {
            graphics.fill(x + 1, y + 1, x + this.width - 1, y + this.height - 1, 1442840575);
         }

         Font font = Minecraft.getInstance().font;
         int textWidth = font.width(this.getMessage());
         float scale = Math.min(MODE_TEXT_SCALE, (float)(this.width - 4) / (float)Math.max(1, textWidth));
         graphics.pose().pushPose();
         graphics.pose()
            .translate(
               (float)(x + this.width / 2.0F),
               (float)y + (float)(this.height - font.lineHeight * scale) / 2.0F,
               0.0F
            );
         graphics.pose().scale(scale, scale, 1.0F);
         graphics.drawCenteredString(font, this.getMessage(), 0, 0, 16777215);
         graphics.pose().popPose();
      }
   }

   private static final class NameBox extends EditBox {
      private NameBox(Font font, int x, int y, int width, int height) {
         super(font, x, y, width, height, Component.empty());
         this.setBordered(false);
         this.setTextColor(16777215);
         this.setMaxLength(32);
      }

      public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         int right = x + this.width;
         int bottom = y + this.height;
         graphics.fill(x, y, right, bottom, -13158601);
         graphics.fill(x + 1, y + 1, right - 1, bottom - 1, -14803426);
         super.renderWidget(graphics, mouseX, mouseY, partialTick);
      }

      public void onClick(double mouseX, double mouseY) {
         super.onClick(mouseX, mouseY);
         this.moveCursorToEnd();
         this.setHighlightPos(0);
      }
   }

   private static final class RadiusBox extends EditBox {
      private final Font font;

      private RadiusBox(Font font, int x, int y, int width, int height) {
         super(font, x, y, width, height, Component.empty());
         this.font = font;
         this.setBordered(false);
         this.setTextColor(16777215);
         this.setMaxLength(2);
      }

      public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         int right = x + this.width;
         int bottom = y + this.height;
         graphics.fill(x, y, right, bottom, -13158601);
         graphics.fill(x + 1, y + 1, right - 1, bottom - 1, -14803426);
         String value = this.getValue();
         int cursor = this.getCursorPosition();
         int textX = value.isEmpty() ? x + 4 : x + (this.width - this.font.width(value)) / 2 + 1;
         int textY = y + 1;
         if (this.isFocused()) {
            String selected = this.getHighlighted();
            if (!selected.isEmpty()) {
               int selectedLength = selected.length();
               int selectedStart = cursor + selectedLength <= value.length() && value.startsWith(selected, cursor)
                  ? cursor
                  : Math.max(0, cursor - selectedLength);
               int selectionLeft = textX + this.font.width(value.substring(0, selectedStart));
               int selectionRight = selectionLeft + this.font.width(selected);
               graphics.fill(selectionLeft, y + 1, selectionRight, y + 9, -1342177281);
            }

            graphics.drawString(this.font, value, textX, textY, 16777215);
            int cursorX = textX + this.font.width(value.substring(0, cursor));
            graphics.fill(cursorX, y + 1, cursorX + 1, y + 9, -3092272);
         } else {
            graphics.drawString(this.font, value, textX, textY, 16777215);
         }
      }

      public void onClick(double mouseX, double mouseY) {
         super.onClick(mouseX, mouseY);
         this.moveCursorToEnd();
         this.setHighlightPos(0);
      }
   }

   private static final class ToggleSwitch extends Button {
      private final FairySpellScreen screen;
      private final boolean barrage;

      private ToggleSwitch(int x, int y, boolean barrage, FairySpellScreen screen) {
         super(x, y, SETTING_FIELD_WIDTH, SETTING_FIELD_HEIGHT, Component.empty(), button -> {}, DEFAULT_NARRATION);
         this.screen = screen;
         this.barrage = barrage;
         this.refresh();
      }

      private boolean isOn() {
         FairySpellMenu menu = (FairySpellMenu)this.screen.menu;
         return this.barrage ? menu.isBarrageAttack() : menu.isAutoAttack();
      }

      public void onPress() {
         if (this.barrage) {
            this.screen.onToggleBarrage();
         } else {
            this.screen.onToggleAutoAttack();
         }
      }

      private void refresh() {
         this.setMessage(Component.translatable(this.isOn() ? "gui.fairy_spellbook.on" : "gui.fairy_spellbook.off"));
      }

      protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
         int x = this.getX();
         int y = this.getY();
         boolean hovered = this.isHoveredOrFocused();
         graphics.fill(x, y, x + this.width, y + this.height, -11908534);
         graphics.fill(x + 1, y + 1, x + this.width - 1, y + this.height - 1, hovered ? -4934476 : -6974059);
         graphics.drawCenteredString(
            Minecraft.getInstance().font,
            this.getMessage(),
            x + this.width / 2,
            y + 1,
            this.isOn() ? -12599489 : 16777215
         );
      }
   }
}
