package cn.blockforge.generated.fairyspellbook.effect;

import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

public final class FairyIceTomb {
   public static final String PROTECTED_TAG = "fairy_spellbook_protected_tomb";
   public static final String HARMLESS_TAG = "fairy_spellbook_harmless_tomb";
   private static final int DURATION_TICKS = 100;

   private FairyIceTomb() {
   }

   public static boolean allowsPassengerDamage(Entity vehicle) {
      return vehicle instanceof IceTombEntity tomb
         && tomb.getPersistentData().getBoolean(PROTECTED_TAG)
         && !tomb.getPersistentData().getBoolean(HARMLESS_TAG);
   }

   public static boolean freeze(ServerLevel level, LivingEntity target, boolean buildUpFrost) {
      if (target.getVehicle() instanceof IceTombEntity) {
         return false;
      }
      IceTombEntity tomb = new IceTombEntity(level, target);
      tomb.setPos(target.position());
      tomb.setEvil();
      tomb.setLifetime(DURATION_TICKS);
      tomb.getPersistentData().putBoolean(PROTECTED_TAG, true);
      if (!buildUpFrost) {
         tomb.getPersistentData().putBoolean(HARMLESS_TAG, true);
      }
      if (!level.addFreshEntity(tomb)) {
         return false;
      }
      if (!target.startRiding(tomb, true)) {
         tomb.discard();
         return false;
      }
      return true;
   }
}
