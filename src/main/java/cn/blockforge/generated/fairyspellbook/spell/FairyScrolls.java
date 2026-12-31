package cn.blockforge.generated.fairyspellbook.spell;

import io.redspace.ironsspellbooks.item.Scroll;
import io.redspace.ironsspellbooks.item.spell_containers.ScrollContainer;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import javax.annotation.Nullable;
import net.minecraft.world.item.ItemStack;

public final class FairyScrolls {
   private FairyScrolls() {}

   public static void set(AbstractSpell spell, int level, ItemStack stack) {
      ScrollContainer.set(stack, spell, level);
   }

   @Nullable
   public static FairySpellData read(ItemStack stack) {
      if (!(stack.getItem() instanceof Scroll)) return null;
      var data = ScrollContainer.getScrollData(stack);
      return data != null && data.getSkill() instanceof AbstractSpell spell
         ? new FairySpellData(spell, data.getLevel()) : null;
   }
}
