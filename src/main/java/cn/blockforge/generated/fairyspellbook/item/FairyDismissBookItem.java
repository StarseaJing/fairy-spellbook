package cn.blockforge.generated.fairyspellbook.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 妖精解雇书：创造模式物品，没有合成配方。
 * 右键已驯服的女仆妖精可以解除她的主人关系，装备和设置都会保留。
 */
public class FairyDismissBookItem extends Item {
   public FairyDismissBookItem(Item.Properties properties) {
      super(properties);
   }

   @Override
   public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
      tooltip.add(Component.translatable("tooltip.fairy_spellbook.fairy_dismiss_book.hint1").withStyle(ChatFormatting.GRAY));
      tooltip.add(Component.translatable("tooltip.fairy_spellbook.fairy_dismiss_book.hint2").withStyle(ChatFormatting.DARK_GRAY));
   }
}
