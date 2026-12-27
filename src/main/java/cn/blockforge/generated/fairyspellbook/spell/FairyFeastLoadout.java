package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.FairyType;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 妖精盛宴的召唤流程：
 * <ul>
 *   <li>生成一只没有穿盔甲、已驯服给施法者的女仆妖精；</li>
 *   <li>把战斗的三个池子（远程/近战/增幅）合并起来，抽 4 个互不相同的战斗卷轴装进 4 个战斗槽位；
 *       把辅助的三个池子（治疗/加成/自愈）合并起来，抽 2 个互不相同的辅助卷轴装进 2 个辅助槽位。</li>
 *   <li>每个槽位的模式由抽到的法术来自哪个池子决定（远程/近战/增幅，或治疗/加成/自愈），卷轴等级随机。</li>
 * </ul>
 */
public final class FairyFeastLoadout {
   private static final String DEFAULT_NAMESPACE = "irons_spellbooks";
   private static final int COMBAT_SLOTS = 4;
   private static final int SUPPORT_SLOTS = 2;

   private FairyFeastLoadout() {
   }

   /** 围绕实际施法者生成，驯服关系始终指向玩家。 */
   @Nullable
   static SummonedFairyEntity summonFairy(ServerLevel level, LivingEntity caster, UUID ownerId, int index, int total, int spellLevel) {
      SummonedFairyEntity fairy = FairySpellbook.SUMMONED_FAIRY.get().create(level);
      if (fairy == null) {
         return null;
      }

      RandomSource random = level.getRandom();
      double angle = (Math.PI * 2.0 / Math.max(1, total)) * index + random.nextDouble() * 0.5;
      double radius = 1.6 + random.nextDouble() * 0.7;
      double x = caster.getX() + Math.cos(angle) * radius;
      double z = caster.getZ() + Math.sin(angle) * radius;
      double y = caster.getY() + 0.7 + random.nextDouble() * 0.5;
      fairy.moveTo(x, y, z, caster.getYRot() + 180.0F, 0.0F);
      fairy.setFairyTypeOrdinal(random.nextInt(FairyType.values().length));
      if (caster instanceof Player player) {
         fairy.tame(player);
      } else {
         fairy.setTame(true, false);
         fairy.setOwnerUUID(ownerId);
      }
      fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);

      FairyState state = fairy.getFairyState();
      state.setAutoAttackEnabled(true);
      state.setBarrageAttackEnabled(true);
      state.setWanderRadius((Integer)FairyConfig.DEFAULT_WANDER_RADIUS.get());
      state.setWanderCenter(x, y, z);

      // 召唤出来的妖精不穿盔甲，手里也不拿东西。
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         fairy.setItemSlot(slot, ItemStack.EMPTY);
      }

      rollSpellLoadout(state, random);

      fairy.initializeFeastHealth(spellLevel);
      fairy.setNoGravity(true);
      fairy.setPersistenceRequired();
      fairy.setRemainingSummonTicks(FairyFeastSpell.DURATION_TICKS);
      return fairy;
   }

   /**
    * 随机给 6 个法术槽位填上卷轴：
    * 战斗栏从远程/近战/增幅合并后的池子里抽 4 个不重复的卷轴，
    * 辅助栏从治疗/加成/自愈合并后的池子里抽 2 个不重复的卷轴；
    * 每个槽位的模式设成抽到的法术所属的池子。
    */
   public static void rollSpellLoadout(FairyState state, RandomSource random) {
      List<PoolEntry> combatPool = new ArrayList<>();
      addPool(combatPool, readPool(FairyConfig.FEAST_POOL_RANGED, ""), FairyState.MODE_RANGED);
      addPool(combatPool, readPool(FairyConfig.FEAST_POOL_MELEE, ""), FairyState.MODE_MELEE);
      addPool(combatPool, readPool(FairyConfig.FEAST_POOL_SELF_BUFF, ""), FairyState.MODE_SELF_BUFF);

      List<PoolEntry> supportPool = new ArrayList<>();
      addPool(supportPool, readPool(FairyConfig.FEAST_POOL_HEAL, ""), FairyState.MODE_HEAL);
      addPool(supportPool, readPool(FairyConfig.FEAST_POOL_BOOST, ""), FairyState.MODE_BOOST);
      addPool(supportPool, readPool(FairyConfig.FEAST_POOL_SELF_HEAL, ""), FairyState.MODE_SELF_HEAL);

      rollSlots(state, 0, COMBAT_SLOTS, combatPool, random);
      rollSlots(state, COMBAT_SLOTS, SUPPORT_SLOTS, supportPool, random);
   }

   /** 把某个模式的池子里的法术加进合并池，同一个法术只保留一次。 */
   private static void addPool(List<PoolEntry> combined, List<AbstractSpell> pool, int mode) {
      for (AbstractSpell spell : pool) {
         boolean exists = false;
         for (PoolEntry entry : combined) {
            if (entry.spell() == spell) {
               exists = true;
               break;
            }
         }

         if (!exists) {
            combined.add(new PoolEntry(spell, mode));
         }
      }
   }

   /** 从合并池里不放回地随机抽若干个法术，依次装进对应的槽位，并把槽位模式设为抽到法术的模式。 */
   private static void rollSlots(FairyState state, int startSlot, int slotCount, List<PoolEntry> combined, RandomSource random) {
      List<PoolEntry> remaining = new ArrayList<>(combined);
      int drawn = Math.min(slotCount, remaining.size());

      for (int i = 0; i < drawn; i++) {
         PoolEntry entry = remaining.remove(random.nextInt(remaining.size()));
         AbstractSpell spell = entry.spell();
         int maxLevel = 1;
         try {
            maxLevel = Math.max(1, spell.getMaxLevel());
         } catch (Exception ignored) {
            maxLevel = 1;
         }

         int level = random.nextInt(maxLevel) + 1;
         int slot = startSlot + i;
         state.setSpell(slot, createScroll(spell, level));
         state.setSlotMode(slot, entry.mode());
      }

      // 池子里法术不够时，把多出来的槽位清空，避免残留旧卷轴和模式。
      for (int i = drawn; i < slotCount; i++) {
         int slot = startSlot + i;
         state.setSpell(slot, ItemStack.EMPTY);
         state.setSlotMode(slot, 0);
      }
   }

   private record PoolEntry(AbstractSpell spell, int mode) {
   }

   private static ItemStack createScroll(AbstractSpell spell, int level) {
      ItemStack stack = new ItemStack(ItemRegistry.SCROLL.get());
      ISpellContainer.createScrollContainer(spell, Math.max(1, level), stack);
      return stack;
   }

   /** 把配置里的逗号分隔法术 ID 解析成法术列表；没写命名空间时默认按 irons_spellbooks 处理。 */
   private static List<AbstractSpell> readPool(net.neoforged.neoforge.common.ModConfigSpec.ConfigValue<String> config, String fallback) {
      String raw;
      try {
         raw = config.get();
      } catch (Exception ignored) {
         raw = fallback;
      }

      List<AbstractSpell> result = new ArrayList<>();
      if (raw == null || raw.isBlank()) {
         return result;
      }

      for (String part : raw.split(",")) {
         String trimmed = part.trim();
         if (trimmed.isEmpty()) {
            continue;
         }

         if (!trimmed.contains(":")) {
            trimmed = DEFAULT_NAMESPACE + ":" + trimmed;
         }

         ResourceLocation id = ResourceLocation.tryParse(trimmed);
         if (id == null) {
            continue;
         }

         AbstractSpell spell = SpellRegistry.getSpell(id);
         if (spell == null || spell == SpellRegistry.none()) {
            continue;
         }

         if (FairyConfig.isBlacklisted(spell.getSpellId())) {
            continue;
         }

         if (!result.contains(spell)) {
            result.add(spell);
         }
      }

      return result;
   }
}
