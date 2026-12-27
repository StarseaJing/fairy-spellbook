package cn.blockforge.generated.fairyspellbook.menu;

import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import javax.annotation.Nullable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class SpellSlotContainer implements Container {
   @Nullable
   private final FairyState state;
   @Nullable
   private final TamableFairyEntity fairy;

   public SpellSlotContainer(@Nullable FairyState state, @Nullable TamableFairyEntity fairy) {
      this.state = state;
      this.fairy = fairy;
   }

   public int getContainerSize() {
      return 6;
   }

   public boolean isEmpty() {
      if (this.state == null) {
         return true;
      } else {
         for (int i = 0; i < 6; i++) {
            if (!this.state.getSpell(i).isEmpty()) {
               return false;
            }
         }

         return true;
      }
   }

   public ItemStack getItem(int index) {
      return this.state != null && index >= 0 && index < 6 ? this.state.getSpell(index) : ItemStack.EMPTY;
   }

   public ItemStack removeItem(int index, int count) {
      ItemStack existing = this.getItem(index);
      if (existing.isEmpty() || count <= 0) {
         return ItemStack.EMPTY;
      }
      // 先原地 split 最后一张会让 setItem 看到两个空栈，跳过施法中断和冷却清零。
      if (count >= existing.getCount()) {
         return this.removeItemNoUpdate(index);
      }
      ItemStack split = existing.split(count);
      this.setChanged();
      return split;
   }

   public ItemStack removeItemNoUpdate(int index) {
      ItemStack existing = this.getItem(index);
      this.setItem(index, ItemStack.EMPTY);
      return existing;
   }

   public void setItem(int index, ItemStack stack) {
      if (this.state != null && index >= 0 && index < 6) {
         ItemStack previous = this.state.getSpell(index);
         ItemStack next = stack == null ? ItemStack.EMPTY : stack;
         boolean changed = !ItemStack.isSameItemSameComponents(previous, next);
         this.state.setSpell(index, next);
         if (changed) {
            // 手动卸下或换掉这一格的卷轴：先中断这一格正在进行的施法，再把这一格的法术冷却清零
            this.cancelCastOnSlot(index);
            this.state.clearSpellCooldown(index);
         }

         this.setChanged();
      }
   }

   private void cancelCastOnSlot(int index) {
      if (this.fairy == null || this.fairy.level().isClientSide || this.state == null) {
         return;
      }

      long now = this.fairy.level().getGameTime();
      FairyState.ContinuousCastSession continuous = this.state.getContinuousCast();
      if (continuous != null && continuous.getSlot() == index) {
         FairySpellCaster.interruptContinuousCast(this.fairy, this.state, now);
      }

      FairyState.MultiCastSession multi = this.state.getMultiCast();
      if (multi != null && multi.getSlot() == index) {
         FairySpellCaster.interruptMultiCast(this.fairy, this.state, now);
      }
   }

   public void setChanged() {
   }

   public boolean stillValid(Player player) {
      return this.state != null;
   }

   public void clearContent() {
      if (this.state != null) {
         for (int i = 0; i < 6; i++) {
            this.setItem(i, ItemStack.EMPTY);
         }
      }
   }
}
