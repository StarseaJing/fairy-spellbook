package cn.blockforge.generated.fairyspellbook.item;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class ArcaneCandyItem extends Item {
   private static final int USE_TICKS = 10;
   private static final float MANA_RESTORE = 50.0F;

   public ArcaneCandyItem() {
      super(new Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.5F).alwaysEdible().build()));
   }

   @Override
   public int getUseDuration(ItemStack stack, LivingEntity consumer) {
      return USE_TICKS;
   }

   @Override
   public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("tooltip.fairy_spellbook.arcane_candy.flavor").withStyle(ChatFormatting.GRAY));
      tooltip.add(Component.translatable("tooltip.fairy_spellbook.arcane_candy.use").withStyle(ChatFormatting.GRAY));
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity consumer) {
      ItemStack remaining = super.finishUsingItem(stack, level, consumer);
      if (!level.isClientSide && consumer instanceof ServerPlayer player) {
         MagicData magic = MagicData.getPlayerMagicData(player);
         magic.addMana(MANA_RESTORE);
         PacketDistributor.sendToPlayer(player, new SyncManaPacket(magic));
      }
      return remaining;
   }
}
