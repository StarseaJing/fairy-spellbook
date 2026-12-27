package cn.blockforge.generated.fairyspellbook.data;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.phys.Vec3;

/**
 * 妖精之匣里存的数据：最多 4 只驯服的女仆妖精，每只保存完整的实体 NBT（装备、法术、设置、名字、主人等），
 * 以及收入时的血量和时间，方便计算“每秒回 1 点血”。
 * 存放顺序像堆栈：后收进来的排在前面（索引 0），放出时也先放排在最前面的那只。
 */
public final class FairyBoxData {
   public static final int MAX_FAIRIES = 4;
   private static final String ROOT_TAG = "FairyBox";
   private static final String LIST_TAG = "Fairies";
   private static final String DATA_TAG = "Data";
   private static final String HEALTH_TAG = "Health";
   private static final String MAX_HEALTH_TAG = "MaxHealth";
   private static final String STORED_AT_TAG = "StoredAt";
   private static final String CUSTOM_NAME_TAG = "CustomName";
   private static final String ARMOR_ITEMS_TAG = "ArmorItems";
   private static final String HAND_ITEMS_TAG = "HandItems";
   private static final float HEAL_PER_SECOND = 1.0F;

   private FairyBoxData() {
   }

   /** 读出匣子中当前存放的妖精。物品组件的修改通过 writeRoot 写回。 */
   private static ListTag getEntries(ItemStack box) {
      return getEntries(readRoot(box));
   }

   private static CompoundTag readRoot(ItemStack box) {
      return box.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
   }

   private static void writeRoot(ItemStack box, CompoundTag root) {
      if (root.isEmpty()) {
         box.remove(DataComponents.CUSTOM_DATA);
      } else {
         box.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
      }
   }

   private static ListTag getEntries(CompoundTag root) {
      if (root.contains(ROOT_TAG, 10)) {
         CompoundTag boxTag = root.getCompound(ROOT_TAG);
         if (boxTag.contains(LIST_TAG, 9)) {
            return boxTag.getList(LIST_TAG, 10);
         }
      }

      return new ListTag();
   }

   @Nullable
   static ListTag getOrCreateEntries(CompoundTag root) {
      if (root.contains(ROOT_TAG) && !root.contains(ROOT_TAG, 10)) {
         return null;
      }
      CompoundTag boxTag;
      if (root.contains(ROOT_TAG, 10)) {
         boxTag = root.getCompound(ROOT_TAG);
      } else {
         boxTag = new CompoundTag();
         root.put(ROOT_TAG, boxTag);
      }

      if (boxTag.contains(LIST_TAG)) {
         // getList 类型不匹配时返回一个未关联到物品的空列表，不能向它写入并报告成功。
         if (!(boxTag.get(LIST_TAG) instanceof ListTag entries)) {
            return null;
         }
         return entries.isEmpty() || entries.getElementType() == 10 ? entries : null;
      } else {
         ListTag list = new ListTag();
         boxTag.put(LIST_TAG, list);
         return list;
      }
   }

   public static int size(ItemStack box) {
      return getEntries(box).size();
   }

   public static boolean isEmpty(ItemStack box) {
      return getEntries(box).isEmpty();
   }

   public static boolean isFull(ItemStack box) {
      return getEntries(box).size() >= MAX_FAIRIES;
   }

   /** 把一只驯服的妖精收进匣子，返回是否成功。无主（被解雇）的妖精不能收。 */
   public static boolean storeFairy(ItemStack box, TamableFairyEntity fairy, long gameTime) {
      if (!fairy.isTame() || fairy.isSummonedFairy()) {
         return false;
      }

      if (isFull(box) || fairy.isPassenger() || fairy.isVehicle()) {
         return false;
      }
      CompoundTag data = new CompoundTag();
      if (!fairy.save(data)) {
         return false;
      }
      CompoundTag entry = storedEntry(data, fairy.getHealth(), fairy.getMaxHealth(), gameTime);
      CompoundTag root = readRoot(box);
      ListTag entries = getOrCreateEntries(root);
      if (entries == null) {
         return false;
      }
      // 堆栈式收纳：最后收进来的排在最前面（索引 0），界面里也显示在最上面。
      entries.add(0, entry);
      writeRoot(box, root);
      return true;
   }

   static CompoundTag storedEntry(CompoundTag data, float health, float maxHealth, long gameTime) {
      CompoundTag entry = new CompoundTag();
      entry.put(DATA_TAG, data);
      entry.putFloat(HEALTH_TAG, health);
      entry.putFloat(MAX_HEALTH_TAG, maxHealth);
      entry.putLong(STORED_AT_TAG, gameTime);
      return entry;
   }

   public static float maxHealth(CompoundTag entry) {
      float max = entry.getFloat(MAX_HEALTH_TAG);
      if (max <= 0.0F) {
         max = Math.max(1.0F, entry.getCompound(DATA_TAG).getFloat("Health"));
      }

      return max;
   }

   public static float baseHealth(CompoundTag entry) {
      return entry.contains(HEALTH_TAG) ? entry.getFloat(HEALTH_TAG) : entry.getCompound(DATA_TAG).getFloat("Health");
   }

   public static long storedAt(CompoundTag entry) {
      return entry.getLong(STORED_AT_TAG);
   }

   /** 匣子里的妖精现在有多少血：收入时是多少血，之后每秒回 1 点，最多回到满血。 */
   public static float currentHealth(CompoundTag entry, long gameTime) {
      return healedHealth(baseHealth(entry), maxHealth(entry), storedAt(entry), gameTime);
   }

   /** 按存放时间和收入时的血量算出当前血量（客户端和服务端都用这个公式）。 */
   public static float healedHealth(float baseHealth, float maxHealth, long storedAt, long gameTime) {
      long elapsed = Math.max(0L, gameTime - storedAt);
      return Math.min(maxHealth, baseHealth + elapsed / 20.0F * HEAL_PER_SECOND);
   }

   public static String name(CompoundTag entry, HolderLookup.Provider registries) {
      CompoundTag data = entry.getCompound(DATA_TAG);
      if (data.contains(CUSTOM_NAME_TAG, 8)) {
         Component customName = Component.Serializer.fromJson(data.getString(CUSTOM_NAME_TAG), registries);
         if (customName != null) {
            return customName.getString();
         }
      }

      return Component.translatable("entity.fairy_spellbook.tamable_fairy").getString();
   }

   public static boolean hasCustomName(CompoundTag entry) {
      return entry.getCompound(DATA_TAG).contains(CUSTOM_NAME_TAG, 8);
   }

   /** 头像预览用的数据 NBT（实体 NBT）。 */
   public static CompoundTag getFairyData(CompoundTag entry) {
      return entry.getCompound(DATA_TAG);
   }

   /** 四点盔甲栏的装备，按原版 NBT 顺序：靴子、护腿、胸甲、头盔。 */
   public static ItemStack[] armor(CompoundTag entry, HolderLookup.Provider registries) {
      return readStacks(entry.getCompound(DATA_TAG).getList(ARMOR_ITEMS_TAG, 10), 4, registries);
   }

   /** 界面显示用的盔甲顺序：头盔、胸甲、护腿、靴子。 */
   public static ItemStack[] armorForDisplay(CompoundTag entry, HolderLookup.Provider registries) {
      ItemStack[] source = armor(entry, registries);
      ItemStack[] result = new ItemStack[source.length];

      for (int i = 0; i < source.length; i++) {
         result[i] = source[source.length - 1 - i];
      }

      return result;
   }

   /** 妖精的 6 个法术槽位里放的卷轴。 */
   public static ItemStack[] spells(CompoundTag entry, HolderLookup.Provider registries) {
      CompoundTag state = entry.getCompound(DATA_TAG).getCompound("FairyState");
      ListTag stored = state.getList("Spells", 10);
      ItemStack[] spells = new ItemStack[6];
      for (int slot = 0; slot < spells.length; slot++) {
         spells[slot] = FairyState.readSpellStack(registries, stored.getCompound(slot));
      }
      return spells;
   }

   private static ItemStack[] readStacks(ListTag list, int count, HolderLookup.Provider registries) {
      ItemStack[] stacks = new ItemStack[count];

      for (int i = 0; i < count; i++) {
         if (i < list.size()) {
            CompoundTag itemTag = list.getCompound(i);
            stacks[i] = ItemStack.parseOptional(registries, itemTag);
         } else {
            stacks[i] = ItemStack.EMPTY;
         }
      }

      return stacks;
   }

   /** 用存下来的 NBT 创建一只妖精（不会加进世界）。 */
   @Nullable
   public static TamableFairyEntity createFairy(CompoundTag entry, net.minecraft.world.level.Level level) {
      CompoundTag data = entry.getCompound(DATA_TAG);
      if (data.isEmpty()) {
         return null;
      }

      Entity entity = (Entity)EntityType.<Entity>create(data, level).orElse(null);
      if (entity instanceof TamableFairyEntity fairy) {
         if (fairy.isSummonedFairy()) return null;
         fairy.setHealth(Math.max(1.0F, currentHealth(entry, level.getGameTime())));
         return fairy;
      }

      if (entity != null) {
         entity.discard();
      }

      return null;
   }

   /** 只有世界接受实体后才移除匣中数据；调用者不再重复添加。 */
   @Nullable
   public static TamableFairyEntity releaseFirst(ItemStack box, ServerLevel level, Vec3 spawnPos, float yRot) {
      CompoundTag root = readRoot(box);
      ListTag entries = getEntries(root);
      TamableFairyEntity fairy = takeFirst(entries, entry -> spawnFairy(entry, level, spawnPos, yRot));
      if (fairy != null) {
         if (entries.isEmpty()) {
            root.remove(ROOT_TAG);
         }
         writeRoot(box, root);
      }
      return fairy;
   }

   /** 操作在副本上执行，返回 null 表示失败，此时不消费原始记录。 */
   @Nullable
   static <T> T takeFirst(ListTag entries, Function<CompoundTag, T> operation) {
      if (entries.isEmpty()) {
         return null;
      }
      T result = operation.apply(entries.getCompound(0).copy());
      if (result != null) {
         entries.remove(0);
      }
      return result;
   }

   @Nullable
   private static TamableFairyEntity spawnFairy(CompoundTag entry, ServerLevel level, Vec3 spawnPos, float yRot) {
      TamableFairyEntity fairy = createFairy(entry, level);
      if (fairy == null) {
         return null;
      }

      fairy.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, yRot, 0.0F);
      fairy.clearTarget();
      // 收进来时在待机（坐下）的妖精，放出来还是待机；其余情况按跟随处理。
      int storedBehaviour = fairy.getFairyState().getBehaviour();
      if (storedBehaviour == FairyState.BEHAVIOUR_SIT) {
         fairy.setBehaviour(FairyState.BEHAVIOUR_SIT);
         fairy.setOrderedToSit(true);
         fairy.setNoAi(true);
         fairy.setNoGravity(false);
         fairy.getNavigation().stop();
         fairy.setCombatLocked(false);
      } else {
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         fairy.setOrderedToSit(false);
         fairy.setNoAi(false);
         fairy.setNoGravity(true);
      }

      fairy.setDeltaMovement(Vec3.ZERO);
      fairy.setPersistenceRequired();
      if (!level.noCollision(fairy, fairy.getBoundingBox()) || !level.addFreshEntity(fairy)) {
         return null;
      }
      return fairy;
   }

   /** 在匣子界面里调整顺序：index 位置的妖精往上（-1）或往下（+1）挪一格。 */
   public static boolean moveEntry(ItemStack box, int index, int direction) {
      CompoundTag root = readRoot(box);
      ListTag entries = getEntries(root);
      int target = index + direction;
      if (index < 0 || index >= entries.size() || target < 0 || target >= entries.size()) {
         return false;
      }

      CompoundTag first = entries.getCompound(index);
      CompoundTag second = entries.getCompound(target);
      entries.set(index, second.copy());
      entries.set(target, first.copy());
      writeRoot(box, root);
      return true;
   }

   /** 界面显示用的条目快照，按当前顺序排列。 */
   public static List<CompoundTag> snapshot(ItemStack box) {
      ListTag entries = getEntries(box);
      List<CompoundTag> result = new ArrayList<>(entries.size());

      for (int i = 0; i < entries.size(); i++) {
         result.add(entries.getCompound(i).copy());
      }

      return result;
   }

   /** 把手里改动过的匣子同步给客户端。 */
   public static void syncHeld(Player player, ItemStack stack, InteractionHand hand) {
      syncSlot(player, stack, hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND);
   }

   public static void syncSlot(Player player, ItemStack stack, int inventoryIndex) {
      if (player instanceof ServerPlayer serverPlayer) {
         serverPlayer.connection.send(new ClientboundContainerSetSlotPacket(-2, serverPlayer.inventoryMenu.getStateId(), inventoryIndex, stack.copy()));
      }
   }

   /** 排序可能变化。只允许写回同一 UUID 的妖精，不以旧的列表下标覆盖其他条目。 */
   static int findEntry(ListTag entries, UUID id) {
      for (int i = 0; i < entries.size(); i++) {
         CompoundTag data = getFairyData(entries.getCompound(i));
         if (data.hasUUID("UUID") && id.equals(data.getUUID("UUID"))) {
            return i;
         }
      }
      return -1;
   }

   public static boolean containsFairy(ItemStack box, UUID id) {
      return findEntry(getEntries(box), id) >= 0;
   }

   public static boolean updateEntry(ItemStack box, TamableFairyEntity fairy, long gameTime) {
      CompoundTag root = readRoot(box);
      ListTag entries = getEntries(root);
      int index = findEntry(entries, fairy.getUUID());
      if (index < 0) {
         return false;
      }

      // 临时实体不 tick：以原条目计算至关菜单时的累计回复，不从打开菜单时重新计时。
      fairy.setHealth(Math.max(1.0F, currentHealth(entries.getCompound(index), gameTime)));
      CompoundTag data = new CompoundTag();
      if (!fairy.save(data)) {
         return false;
      }
      entries.set(index, storedEntry(data, fairy.getHealth(), fairy.getMaxHealth(), gameTime));
      writeRoot(box, root);
      return true;
   }
}
