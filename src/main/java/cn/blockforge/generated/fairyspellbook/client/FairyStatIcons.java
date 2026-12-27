package cn.blockforge.generated.fairyspellbook.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class FairyStatIcons {
   private static final ResourceLocation HEART_CONTAINER = ResourceLocation.withDefaultNamespace("hud/heart/container");
   private static final ResourceLocation HEART_FULL = ResourceLocation.withDefaultNamespace("hud/heart/full");
   private static final ResourceLocation ARMOR_FULL = ResourceLocation.withDefaultNamespace("hud/armor_full");
   static final int SIZE = 9;

   private FairyStatIcons() {
   }

   static void drawHeart(GuiGraphics graphics, int x, int y) {
      graphics.blitSprite(HEART_CONTAINER, x, y, SIZE, SIZE);
      graphics.blitSprite(HEART_FULL, x, y, SIZE, SIZE);
   }

   static void drawArmor(GuiGraphics graphics, int x, int y) {
      graphics.blitSprite(ARMOR_FULL, x, y, SIZE, SIZE);
   }
}
