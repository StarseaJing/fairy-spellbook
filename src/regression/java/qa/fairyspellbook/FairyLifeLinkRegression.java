package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

/** No waiting between owner, effect or world membership changes and damage. */
final class FairyLifeLinkRegression {
   static void verify(ServerLevel level) {
      TamableAnimal victim = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal ally = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      UUID owner = UUID.randomUUID();
      var link = FairySpellbook.LIFE_LINK_EFFECT.get();
      Vec3 center = Vec3.atCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 32));
      try {
         victim.setPos(center.add(-40, 0, 0));
         ally.setPos(center.add(40, 0, 0));
         for (TamableAnimal pet : List.of(victim, ally)) {
            pet.setTame(true);
            pet.setOwnerUUID(owner);
            level.getChunkAt(pet.blockPosition());
            if (!level.addFreshEntity(pet)) throw new AssertionError("Missing fairy");
         }
         victim.addEffect(new MobEffectInstance(link, 200));
         checkHit(level, victim, ally, false);
         ally.addEffect(new MobEffectInstance(link, 200));
         checkHit(level, victim, ally, true);
         ally.setOwnerUUID(UUID.randomUUID());
         checkHit(level, victim, ally, false);
         ally.setOwnerUUID(owner);
         checkHit(level, victim, ally, true);
         ally.removeEffect(link);
         checkHit(level, victim, ally, false);
         ally.addEffect(new MobEffectInstance(link, 200));
         ally.discard();
         checkHit(level, victim, ally, false);
         System.out.println("FAIRY_LINK_PASS: 80 blocks, ownership, effect and removal");
      } finally {
         victim.discard();
         ally.discard();
      }
   }

   private static void checkHit(ServerLevel level, TamableAnimal victim, TamableAnimal ally, boolean linked) {
      victim.invulnerableTime = 0;
      float a = victim.getHealth(), b = ally.getHealth();
      if (!victim.hurt(level.damageSources().magic(), 4)
         || Math.abs(a - victim.getHealth() - (linked ? 2 : 4)) > 0.001F
         || Math.abs(b - ally.getHealth() - (linked ? 2 : 0)) > 0.001F) {
         throw new AssertionError("Incorrect life link damage: " + (a - victim.getHealth()) + " / " + (b - ally.getHealth()));
      }
   }
}
