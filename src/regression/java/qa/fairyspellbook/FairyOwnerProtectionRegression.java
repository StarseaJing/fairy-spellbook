package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.acid_orb.AcidOrb;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Actual Iron's Spellbooks area casts, with a second entity in the same area as a positive control. */
final class FairyOwnerProtectionRegression {
   static void verify(ServerLevel level) {
      Vec3 center = Vec3.atCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 15));
      LivingEntity owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "MagicOwner"));
      TamableAnimal fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      LivingEntity other = EntityType.COW.create(level);
      try {
         owner.setPos(center.add(1, 0, 0));
         fairy.setPos(center);
         other.setPos(center.add(-1, 0, 0));
         fairy.setOwnerUUID(owner.getUUID());
         fairy.setTame(true);
         check(level.addFreshEntity(owner) && level.addFreshEntity(fairy) && level.addFreshEntity(other), "Cannot add spell test entities");
         owner.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 73));
         int initialFire = owner.getRemainingFireTicks();
         float health = owner.getHealth();
         var heat = SpellRegistry.HEAT_SURGE_SPELL.get();
         check(!DamageSources.applyDamage(owner, 4, heat.getDamageSource(fairy)), "Friendly spell damage accepted");
         heat.onCast(level, 2, fairy, CastSource.MOB, new MagicData(true));
         SpellRegistry.FROSTWAVE_SPELL.get().onCast(level, 2, fairy, CastSource.MOB, new MagicData(true));
         check(owner.getHealth() == health && owner.getRemainingFireTicks() == initialFire, "Owner injured or ignited");
         var rend = MobEffectRegistry.REND.get();
         var chilled = MobEffectRegistry.CHILLED.get();
         check(!owner.hasEffect(rend) && !owner.hasEffect(chilled), "Owner hit by Heat Surge or Frostwave");
         check(other.hasEffect(rend) && other.hasEffect(chilled) && other.getRemainingFireTicks() > 0, "Area spells did not reach control");
         check(owner.hasEffect(MobEffects.WEAKNESS) && owner.getEffect(MobEffects.WEAKNESS).getDuration() == 73, "Existing effect lost");

         other.removeEffect(rend);
         new Splash(level, fairy).hit(center);
         check(!owner.hasEffect(rend) && other.hasEffect(rend), "Acid splash did not distinguish owner from control");

         // Changing the caster relationship must immediately remove the exemption.
         fairy.setOwnerUUID(UUID.randomUUID());
         heat.onCast(level, 2, fairy, CastSource.MOB, new MagicData(true));
         check(owner.hasEffect(rend) && owner.getRemainingFireTicks() > 0, "Non-owner unexpectedly immune");
         System.out.println("FAIRY_OWNER_PROTECTION_PASS: Heat Surge, Frostwave, Acid Orb, friendly damage and non-owner control");
      } finally {
         owner.discard();
         fairy.discard();
         other.discard();
      }
   }

   private static final class Splash extends AcidOrb {
      Splash(ServerLevel level, LivingEntity caster) {
         super(level, caster);
         setRendLevel(1);
         setRendDuration(80);
      }

      void hit(Vec3 position) {
         ((Entity)this).setPos(position);
         super.onHit(new BlockHitResult(position, Direction.UP, BlockPos.containing(position), false));
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
