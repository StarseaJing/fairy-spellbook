// Adapted from Touhou Little Maid: Spell, Copyright (c) DreamCat, MIT (see META-INF/LICENSE).
package cn.blockforge.generated.fairyspellbook.api;

import javax.annotation.Nullable;
import net.minecraft.world.entity.LivingEntity;

/** 公开血条与战斗生命不同的实体可实现此接口；一般实体直接使用原版生命及死亡状态。 */
public interface CombatHealth {
   float combatHealth();
   float combatMaxHealth();

   static float ratio(@Nullable LivingEntity entity) {
      if (entity == null) {
         return 1.0F;
      }
      if (entity instanceof CombatHealth custom) {
         return custom.combatRatio();
      }
      float max = entity.getMaxHealth();
      return max > 0 ? entity.getHealth() / max : 1.0F;
   }

   default float combatRatio() {
      float max = combatMaxHealth();
      return max > 0 ? combatHealth() / max : 1.0F;
   }

   static boolean isAlive(@Nullable LivingEntity entity) {
      if (entity == null || entity.isRemoved()) {
         return false;
      }
      return entity instanceof CombatHealth custom ? custom.combatHealth() > 0 : entity.isAlive() && !entity.isDeadOrDying();
   }
}
