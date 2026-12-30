package cn.blockforge.generated.fairyspellbook.menu;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import io.redspace.ironsspellbooks.api.item.IScroll;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

public class FairySpellMenu extends AbstractContainerMenu {
   public static final int SPELL_SLOTS = 6;
   public static final int ARMOR_SLOTS = 4;
   public static final int FIXED_SLOTS = 10;
   @Nullable
   private final TamableFairyEntity fairy;
   private final int[] slotModes;
   private int wanderRadius;
   private boolean autoAttack;
   private boolean barrageAttack;
   private String fairyName;
   /** 使用匣子编辑时锁定所在背包格，避免关菜单时向已移走的物品写入。 */
   @Nullable
   private ItemStack boxStack;
   private int boxSlot = -1;
   private final SimpleContainerData cooldownData = new SimpleContainerData(16);

   private record ClientTarget(@Nullable TamableFairyEntity fairy, int boxSlot) {}

   public FairySpellMenu(int windowId, Inventory inventory, FriendlyByteBuf data) {
      this(windowId, inventory, readClientTarget(inventory, data), data);
   }

   private FairySpellMenu(int windowId, Inventory inventory, ClientTarget target, FriendlyByteBuf data) {
      this(
         windowId,
         inventory,
         target.fairy(),
         readModes(data),
         readWanderRadius(data),
         readAutoAttack(data),
         readBarrageAttack(data),
         data.readUtf(32)
      );
      this.boxSlot = target.boxSlot();
   }

   public FairySpellMenu(int windowId, Inventory inventory, @Nullable TamableFairyEntity fairy) {
      this(
         windowId,
         inventory,
         fairy,
         modesFromState(fairy),
         wanderRadiusFromState(fairy),
         autoAttackFromState(fairy),
         barrageAttackFromState(fairy),
         nameFromState(fairy)
      );
   }

   /** 从妖精之匣界面直接打开的菜单：妖精是从匣子 NBT 里临时创建出来的，关闭界面时把改动写回匣子。 */
   public FairySpellMenu(int windowId, Inventory inventory, @Nullable TamableFairyEntity fairy, InteractionHand hand) {
      this(windowId, inventory, fairy);
      this.boxSlot = hand == InteractionHand.MAIN_HAND ? inventory.selected : Inventory.SLOT_OFFHAND;
      this.boxStack = inventory.getItem(this.boxSlot);
   }

   public FairySpellMenu(
      int windowId,
      Inventory inventory,
      @Nullable TamableFairyEntity fairy,
      int[] modes,
      int wanderRadius,
      boolean autoAttack,
      boolean barrageAttack,
      String fairyName
   ) {
      super((MenuType)FairySpellbook.FAIRY_MENU.get(), windowId);
      this.fairy = fairy;
      this.slotModes = new int[6];

      for (int i = 0; i < 6; i++) {
         this.slotModes[i] = Math.floorMod(i < modes.length ? modes[i] : 0, FairyState.modeCount(i));
      }

      this.wanderRadius = Math.max(4, Math.min(64, wanderRadius));
      this.autoAttack = autoAttack;
      this.barrageAttack = barrageAttack;
      this.fairyName = fairyName == null ? "" : fairyName;
      if (fairy != null) {
         // 先把血条和行动模式填上初值，免得第一次同步前界面是空的
         this.cooldownData.set(12, fairy.getBehaviour());
         this.cooldownData.set(13, (int)Math.round((double)fairy.getHealth() * 100.0));
         this.cooldownData.set(14, (int)Math.round((double)fairy.getMaxHealth() * 100.0));
         this.cooldownData.set(15, (int)Math.round((double)fairy.getArmorValue() * 100.0));
      }

      this.addDataSlots(this.cooldownData);
      FairyState state = fairy != null ? fairy.getFairyState() : null;
      SpellSlotContainer spellContainer = new SpellSlotContainer(state, fairy);
      EquipmentContainer equipmentContainer = new EquipmentContainer(fairy);

      // 战斗法术槽：横向 4 个，间距 28；坐标对准贴图上画好的凹槽（内框从 29,27 开始）
      for (int i = 0; i < 4; i++) {
         this.addSlot(new FairySpellMenu.SpellSlot(spellContainer, i, 29 + i * 28, 27));
      }

      // 辅助法术槽：横向 2 个
      for (int i = 0; i < 2; i++) {
         this.addSlot(new FairySpellMenu.SpellSlot(spellContainer, 4 + i, 29 + i * 28, 63));
      }

      // 盔甲槽：右侧竖向 4 个，间距 22
      this.addSlot(new FairySpellMenu.ArmorSlot(equipmentContainer, 0, 177, 27, EquipmentSlot.HEAD, fairy));
      this.addSlot(new FairySpellMenu.ArmorSlot(equipmentContainer, 1, 177, 49, EquipmentSlot.CHEST, fairy));
      this.addSlot(new FairySpellMenu.ArmorSlot(equipmentContainer, 2, 177, 71, EquipmentSlot.LEGS, fairy));
      this.addSlot(new FairySpellMenu.ArmorSlot(equipmentContainer, 3, 177, 93, EquipmentSlot.FEET, fairy));

      for (int row = 0; row < 3; row++) {
         for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col + row * 9 + 9, 24 + col * 18, 141 + row * 18));
         }
      }

      for (int col = 0; col < 9; col++) {
         this.addSlot(new Slot(inventory, col, 24 + col * 18, 199));
      }
   }

   private static int[] readModes(FriendlyByteBuf data) {
      int[] modes = new int[6];

      for (int i = 0; i < 6; i++) {
         modes[i] = data.readUnsignedByte();
      }

      return modes;
   }

   private static int[] modesFromState(@Nullable TamableFairyEntity fairy) {
      int[] modes = new int[6];
      FairyState state = fairy != null ? fairy.getFairyState() : null;
      if (state != null) {
         for (int i = 0; i < 6; i++) {
            modes[i] = state.getSlotMode(i);
         }
      }

      return modes;
   }

   private static int readWanderRadius(FriendlyByteBuf data) {
      return data.readVarInt();
   }

   private static boolean readAutoAttack(FriendlyByteBuf data) {
      return data.readUnsignedByte() != 0;
   }

   private static boolean readBarrageAttack(FriendlyByteBuf data) {
      return data.readUnsignedByte() != 0;
   }

   private static int wanderRadiusFromState(@Nullable TamableFairyEntity fairy) {
      return fairy != null ? fairy.getFairyState().getWanderRadius() : 10;
   }

   private static boolean autoAttackFromState(@Nullable TamableFairyEntity fairy) {
      return fairy != null && fairy.getFairyState().isAutoAttackEnabled();
   }

   private static boolean barrageAttackFromState(@Nullable TamableFairyEntity fairy) {
      return fairy == null || fairy.getFairyState().isBarrageAttackEnabled();
   }

   public static String nameFromState(@Nullable TamableFairyEntity fairy) {
      // 命名牌和其他模组可以赋予超过菜单协议上限的名字；仅限制传输，不修改实体。
      return limitName(fairy != null && fairy.getCustomName() != null ? fairy.getCustomName().getString() : "");
   }

   static String limitName(String name) {
      return name.length() <= 32 ? name : name.substring(0, Character.isHighSurrogate(name.charAt(31)) ? 31 : 32);
   }

   @Nullable
   private static TamableFairyEntity findFairy(Inventory inventory, int entityId) {
      return inventory.player.level().getEntity(entityId) instanceof TamableFairyEntity found ? found : null;
   }

   /**
    * 客户端读取菜单同步数据里的妖精：
    * 普通情况按实体 ID 去世界里找；从妖精之匣界面打开时实体不存在于世界，改为从匣子物品的 NBT 造一个客户端用的临时妖精，
    * 这样法术槽和盔甲槽也能正常显示物品。
    */
   private static ClientTarget readClientTarget(Inventory inventory, FriendlyByteBuf data) {
      int entityId = data.readVarInt();
      if (entityId == -2) {
         int hand = data.readUnsignedByte();
         int index = data.readUnsignedByte();
         return new ClientTarget(findBoxFairy(inventory, hand == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND, index),
            hand == 0 ? inventory.selected : Inventory.SLOT_OFFHAND);
      }

      return new ClientTarget(entityId < 0 ? null : findFairy(inventory, entityId), -1);
   }

   @Nullable
   private static TamableFairyEntity findBoxFairy(Inventory inventory, InteractionHand hand, int index) {
      ItemStack box = inventory.player.getItemInHand(hand);
      if (!(box.getItem() instanceof FairyBoxItem)) {
         return null;
      }

      List<CompoundTag> entries = FairyBoxData.snapshot(box);
      if (index < 0 || index >= entries.size()) {
         return null;
      }

      return FairyBoxData.createFairy(entries.get(index), inventory.player.level());
   }

   public int getSlotMode(int slot) {
      return slot >= 0 && slot < 6 ? this.slotModes[slot] : 0;
   }

   public void setSlotMode(int slot, int mode) {
      if (slot >= 0 && slot < 6) {
         this.slotModes[slot] = Math.floorMod(mode, FairyState.modeCount(slot));
      }
   }

   public int getWanderRadius() {
      return this.wanderRadius;
   }

   public void setWanderRadius(int wanderRadius) {
      this.wanderRadius = Math.max(4, Math.min(64, wanderRadius));
   }

   public boolean isAutoAttack() {
      return this.autoAttack;
   }

   public boolean isBarrageAttack() {
      return this.barrageAttack;
   }

   public void broadcastChanges() {
      if (this.fairy != null && !this.fairy.level().isClientSide) {
         long now = this.fairy.level().getGameTime();
         FairyState state = this.fairy.getFairyState();

         for (int i = 0; i < 6; i++) {
            long remaining = Math.max(0L, state.getSpellReadyAt(i) - now);
            long total = state.getSpellCooldownTotal(i);
            if (remaining <= 0L) {
               remaining = 0L;
               total = 0L;
            } else if (total < remaining) {
               total = remaining;
            }

            this.cooldownData.set(i * 2, (int)Math.min(Integer.MAX_VALUE, remaining));
            this.cooldownData.set(i * 2 + 1, (int)Math.min(Integer.MAX_VALUE, total));
         }

         // 第 13～16 个数据槽同步血条、护甲条和当前行动模式
         this.cooldownData.set(12, state.getBehaviour());
         this.cooldownData.set(13, (int)Math.round((double)this.fairy.getHealth() * 100.0));
         this.cooldownData.set(14, (int)Math.round((double)this.fairy.getMaxHealth() * 100.0));
         this.cooldownData.set(15, (int)Math.round((double)this.fairy.getArmorValue() * 100.0));
      }

      super.broadcastChanges();
   }

   public int getCooldownRemaining(int slot) {
      return slot >= 0 && slot < 6 ? this.cooldownData.get(slot * 2) : 0;
   }

   public int getCooldownTotal(int slot) {
      return slot >= 0 && slot < 6 ? this.cooldownData.get(slot * 2 + 1) : 0;
   }

   /** 这只妖精当前的行动模式：0 跟随、1 待机、2 游荡。 */
   public int getFairyBehaviour() {
      return this.cooldownData.get(12);
   }

   public float getFairyHealth() {
      return this.cooldownData.get(13) / 100.0F;
   }

   public float getFairyMaxHealth() {
      return this.cooldownData.get(14) / 100.0F;
   }

   /** 这只妖精当前的护甲值（由盔甲槽里的装备提供）。 */
   public float getFairyArmor() {
      return this.cooldownData.get(15) / 100.0F;
   }

   public float getCooldownPercent(int slot) {
      int remaining = this.getCooldownRemaining(slot);
      int total = this.getCooldownTotal(slot);
      if (remaining <= 0 || total <= 0) {
         return 0.0F;
      }

      return Math.min(1.0F, (float)remaining / (float)total);
   }

   public void setAutoAttack(boolean autoAttack) {
      this.autoAttack = autoAttack;
   }

   public void setBarrageAttack(boolean barrageAttack) {
      this.barrageAttack = barrageAttack;
   }

   public String getFairyName() {
      return this.fairyName;
   }

   public void setFairyName(String fairyName) {
      this.fairyName = fairyName == null ? "" : fairyName;
   }

   public boolean applyModeFromClient(ServerPlayer player, int slot, int mode) {
      if (slot >= 0 && slot < 6 && mode >= 0 && mode < FairyState.modeCount(slot)) {
         FairyState state = this.editableState(player);
         if (state == null) {
            return false;
         } else {
            state.setSlotMode(slot, mode);
            this.setSlotMode(slot, mode);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean applyWanderRadiusFromClient(ServerPlayer player, int radius) {
      if (radius >= 4 && radius <= 64) {
         FairyState state = this.editableState(player);
         if (state == null) {
            return false;
         } else {
            state.setWanderRadius(radius);
            this.setWanderRadius(radius);
            return true;
         }
      } else {
         return false;
      }
   }

   public boolean applyAutoAttackFromClient(ServerPlayer player, boolean enabled) {
      FairyState state = this.editableState(player);
      if (state == null) {
         return false;
      } else {
         state.setAutoAttackEnabled(enabled);
         this.setAutoAttack(enabled);
         return true;
      }
   }

   public boolean applyBarrageAttackFromClient(ServerPlayer player, boolean enabled) {
      FairyState state = this.editableState(player);
      if (state == null) {
         return false;
      } else {
         state.setBarrageAttackEnabled(enabled);
         this.setBarrageAttack(enabled);
         return true;
      }
   }

   /** 修改妖精名字，相当于用命名牌：留空表示取消命名。 */
   public boolean applyNameFromClient(ServerPlayer player, String name) {
      if (!this.stillValid(player) || this.fairy == null || !FairyHelper.isOwner(this.fairy, player)) {
         return false;
      }

      String trimmed = limitName(name == null ? "" : name.trim());

      if (trimmed.isEmpty()) {
         this.fairy.setCustomName(null);
         this.fairy.setCustomNameVisible(false);
      } else {
         this.fairy.setCustomName(Component.literal(trimmed));
         this.fairy.setCustomNameVisible(false);
      }

      this.fairyName = trimmed;
      return true;
   }

   @Nullable
   private FairyState editableState(ServerPlayer player) {
      return this.stillValid(player) && this.fairy != null && FairyHelper.isOwner(this.fairy, player) ? this.fairy.getFairyState() : null;
   }

   @Override
   public void clicked(int slotId, int button, ClickType type, Player player) {
      if (this.boxSlot >= 0) {
         if (type == ClickType.SWAP && button == this.boxSlot) {
            return;
         }
         if (slotId >= 0 && slotId < this.slots.size()) {
            Slot slot = this.slots.get(slotId);
            if (slot.container == player.getInventory() && slot.getContainerSlot() == this.boxSlot) {
               return;
            }
         }
      }
      super.clicked(slotId, button, type, player);
   }

   public boolean stillValid(Player player) {
      if (this.boxSlot >= 0) {
         ItemStack held = player.getInventory().getItem(this.boxSlot);
         return (this.boxStack == null || held == this.boxStack) && held.getItem() instanceof FairyBoxItem
            && this.fairy != null && FairyBoxData.containsFairy(held, this.fairy.getUUID());
      }

      return this.fairy != null && this.fairy.isAlive() && player.distanceToSqr(this.fairy) < 64.0;
   }

   @Override
   public void removed(Player player) {
      super.removed(player);
      if (this.boxStack == null || this.fairy == null || player == null || player.level().isClientSide) {
         return;
      }

      if (this.stillValid(player) && FairyBoxData.updateEntry(this.boxStack, this.fairy, player.level().getGameTime())) {
         FairyBoxData.syncSlot(player, this.boxStack, this.boxSlot);
      }

      // 临时创建出来的妖精没有加入世界，关闭界面后释放掉，避免一直留在内存里。
      this.fairy.discard();
   }

   public ItemStack quickMoveStack(Player player, int index) {
      Slot slot = (Slot)this.slots.get(index);
      if (slot != null && slot.hasItem()) {
         // moveItemStackTo 会消耗传入栈。卷轴使用副本，以便容器识别由有到无的变化。
         ItemStack stack = index < SPELL_SLOTS ? slot.getItem().copy() : slot.getItem();
         ItemStack original = stack.copy();
         if (index < 10) {
            if (!this.moveItemStackTo(stack, 10, this.slots.size(), true)) {
               return ItemStack.EMPTY;
            }
         } else if (stack.getItem() instanceof IScroll) {
            if (!this.moveItemStackTo(stack, 0, 6, false)) {
               return ItemStack.EMPTY;
            }
         } else {
            if (!(stack.getItem() instanceof ArmorItem)) {
               return ItemStack.EMPTY;
            }

            if (!this.moveItemStackTo(stack, 6, 10, false)) {
               return ItemStack.EMPTY;
            }
         }

         if (stack.isEmpty() || index < SPELL_SLOTS) {
            slot.setByPlayer(stack.isEmpty() ? ItemStack.EMPTY : stack);
         } else {
            slot.setChanged();
         }

         if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
         } else {
            slot.onTake(player, stack);
            return original;
         }
      } else {
         return ItemStack.EMPTY;
      }
   }

   public static class ArmorSlot extends Slot {
      private final EquipmentSlot equipmentSlot;
      private final LivingEntity wearer;

      public ArmorSlot(Container container, int index, int x, int y, EquipmentSlot equipmentSlot, @Nullable LivingEntity wearer) {
         super(container, index, x, y);
         this.equipmentSlot = equipmentSlot;
         this.wearer = wearer;
         // 空槽时画原版的盔甲空置花纹，一眼看出这个格子放头盔、胸甲、护腿还是靴子
         ResourceLocation emptyIcon = switch (equipmentSlot) {
            case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
            case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
            case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
            case FEET -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            default -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
         };
         this.setBackground(InventoryMenu.BLOCK_ATLAS, emptyIcon);
      }

      public boolean mayPlace(ItemStack stack) {
         return this.wearer != null && stack.canEquip(this.equipmentSlot, this.wearer);
      }

      public int getMaxStackSize() {
         return 1;
      }
   }

   public static class SpellSlot extends Slot {
      public SpellSlot(Container container, int index, int x, int y) {
         super(container, index, x, y);
      }

      public boolean mayPlace(ItemStack stack) {
         return stack.getItem() instanceof IScroll;
      }

      public int getMaxStackSize() {
         return 1;
      }
   }
}
