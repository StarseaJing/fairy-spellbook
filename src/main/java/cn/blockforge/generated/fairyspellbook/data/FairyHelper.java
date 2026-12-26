package cn.blockforge.generated.fairyspellbook.data;

import cn.blockforge.generated.fairyspellbook.api.CombatHealth;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class FairyHelper {
   private FairyHelper() {
   }

   /** 驯服和生命联结使用玩家的 UUID；铁魔法的召唤记录则始终归实际施法者。 */
   @Nullable
   public static UUID spellOwnerId(LivingEntity caster) {
      if (caster instanceof Player player) return player.getUUID();
      if (caster instanceof EntityMaid maid && maid.isTame()) return maid.getOwnerUUID();
      if (caster instanceof TamableFairyEntity fairy && fairy.isTame()) return fairy.getOwnerUUID();
      return null;
   }

   public static boolean isAlly(@Nullable TamableFairyEntity fairy, @Nullable Entity other) {
      if (fairy == null || other == null) {
         return false;
      } else if (other == fairy) {
         return true;
      } else if (isOwnSummon(fairy, other)) {
         // 妖精自己召唤出来的东西（铁魔法的召唤物、妖精盛宴召唤的同伴妖精）永远算自己人。
         // 否则妖精会把自己的召唤物当成战斗目标，一直处于“交战中”，脱战 10 秒收回就永远不会触发。
         return true;
      } else if (!fairy.isTame()) {
         // 无主（被解雇）的妖精对谁都不算盟友，被打时才能还手。
         return false;
      } else {
         UUID owner = fairy.getOwnerUUID();
         if (owner == null) {
            return FairyAlliance.areFriendly(fairy, other);
         }

         if (owner.equals(other.getUUID())) {
            return true;
         }

         // 同一个主人的其他女仆妖精（比如妖精盛宴召唤出来的同伴）也算盟友。
         if (other instanceof TamableFairyEntity otherFairy && owner.equals(otherFairy.getOwnerUUID())) {
            return true;
         }

         return FairyAlliance.areFriendly(fairy, other);
      }
   }

   /** 判断 other 是不是这只妖精（或它主人）名下的召唤物。 */
   public static boolean isOwnSummon(@Nullable TamableFairyEntity fairy, @Nullable Entity other) {
      if (fairy == null || other == null || other == fairy) {
         return false;
      }

      try {
         Entity summoner = SummonManager.getOwner(other);
         if (summoner == null) {
            return false;
         }

         if (summoner == fairy) {
            return true;
         }

         UUID owner = fairy.isTame() ? fairy.getOwnerUUID() : null;
         if (owner == null) {
            return false;
         }

         if (owner.equals(summoner.getUUID())) {
            return true;
         }

         return summoner instanceof TamableFairyEntity otherFairy && owner.equals(otherFairy.getOwnerUUID());
      } catch (RuntimeException | LinkageError ignored) {
         return false;
      }
   }

   public static boolean isOwner(@Nullable TamableFairyEntity fairy, @Nullable Entity entity) {
      if (fairy != null && entity != null && fairy.isTame()) {
         UUID owner = fairy.getOwnerUUID();
         return owner != null && owner.equals(entity.getUUID());
      } else {
         return false;
      }
   }

   public static float healthRatio(@Nullable LivingEntity entity) {
      return CombatHealth.ratio(entity);
   }

   public static boolean isCombatAlive(@Nullable LivingEntity entity) {
      return CombatHealth.isAlive(entity);
   }

   public static boolean isAttackableTarget(@Nullable LivingEntity entity) {
      return isCombatAlive(entity) && !entity.isSpectator() && !(entity instanceof Player player && player.isCreative());
   }
}
