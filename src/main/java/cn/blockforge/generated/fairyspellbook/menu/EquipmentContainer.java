package cn.blockforge.generated.fairyspellbook.menu;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import javax.annotation.Nullable;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class EquipmentContainer implements Container {
   private static final EquipmentSlot[] SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   @Nullable
   private final TamableFairyEntity fairy;

   public EquipmentContainer(@Nullable TamableFairyEntity fairy) {
      this.fairy = fairy;
   }

   public int getContainerSize() {
      return SLOTS.length;
   }

   public boolean isEmpty() {
      if (this.fairy == null) {
         return true;
      } else {
         for (EquipmentSlot slot : SLOTS) {
            if (!this.fairy.getItemBySlot(slot).isEmpty()) {
               return false;
            }
         }

         return true;
      }
   }

   public ItemStack getItem(int index) {
      return this.fairy != null && index >= 0 && index < SLOTS.length ? this.fairy.getItemBySlot(SLOTS[index]) : ItemStack.EMPTY;
   }

   public ItemStack removeItem(int index, int count) {
      ItemStack existing = this.getItem(index);
      if (existing.isEmpty()) {
         return ItemStack.EMPTY;
      } else {
         ItemStack split = existing.split(count);
         this.setItem(index, existing.isEmpty() ? ItemStack.EMPTY : existing);
         return split;
      }
   }

   public ItemStack removeItemNoUpdate(int index) {
      ItemStack existing = this.getItem(index);
      this.setItem(index, ItemStack.EMPTY);
      return existing;
   }

   public void setItem(int index, ItemStack stack) {
      if (this.fairy != null && index >= 0 && index < SLOTS.length) {
         this.fairy.setItemSlot(SLOTS[index], stack);
      }
   }

   public void setChanged() {
      if (this.fairy != null) {
         this.fairy.setPersistenceRequired();
      }
   }

   public boolean stillValid(Player player) {
      return this.fairy != null && this.fairy.isAlive();
   }

   public void clearContent() {
      if (this.fairy != null) {
         for (EquipmentSlot slot : SLOTS) {
            this.fairy.setItemSlot(slot, ItemStack.EMPTY);
         }
      }
   }

   public static EquipmentSlot slotFor(int index) {
      return SLOTS[index];
   }
}
