package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** No attacker is ticked or allowed to hit the owner before the fairy acquires its target. */
final class FairyGuardRegression {
   static void verify(ServerLevel level) {
      Vec3 origin = Vec3.atBottomCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 48));
      verifyRadius(level, origin);
      Player owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "GuardOwner"));
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      // tickNonPassenger advances the fairy, but the server clock is fixed inside this callback.
      // Vanilla 1.20.1 only starts new goals on even (serverTick + entityId) ticks.
      if (((level.getServer().getTickCount() + pet.getId()) & 1) != 0) {
         fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         pet = fairy;
      }
      final TamableAnimal shooter = pet;
      TamableAnimal wolf = EntityType.WOLF.create(level);
      Mob close = EntityType.ZOMBIE.create(level);
      Mob distant = EntityType.SKELETON.create(level);
      Mob piglin = EntityType.PIGLIN.create(level);
      List<Entity> spawned = new ArrayList<>();
      try {
         add(level, spawned, owner, origin);
         pet.setTame(true);
         pet.setOwnerUUID(owner.getUUID());
         pet.setNoGravity(true);
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         add(level, spawned, pet, origin.add(2, 0.6, 0));
         wolf.setTame(true);
         wolf.setOwnerUUID(owner.getUUID());
         add(level, spawned, wolf, origin.add(0, 0, -2));
         add(level, spawned, close, origin.add(-5, 0, 0));
         add(level, spawned, distant, origin.add(0, -35, 0));
         add(level, spawned, piglin, origin.add(10, 0, 0));
         check(pet.getOwner() == owner, "Owner not resolved");

         wolf.setTarget(owner);
         close.setTarget(piglin);
         distant.setTarget(owner);
         tick(level, pet);
         check(pet.getTarget() == null, "Selected an ally, bystander or out-of-range mob");

         distant.setPos(origin.add(8, 0, 0));
         close.setTarget(owner);
         check(close.getTarget() == owner && distant.getTarget() == owner, "Missing attack intent");
         fairy.setBehaviour(FairyState.BEHAVIOUR_SIT);
         tick(level, pet);
         check(pet.getTarget() == null, "Sitting fairy started combat");
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         FairySuppressionZone.refresh(owner, 12);
         tick(level, pet);
         check(pet.getTarget() == null, "Suppressed fairy started combat");
         FairySuppressionZone.release(owner);

         tick(level, pet);
         check(pet.getTarget() == close && fairy.canEngage(close), "Failed to intercept nearest threat");
         check(!fairy.getFairyState().isAutoAttackEnabled(), "Guard changed the player's setting");
         distant.setPos(origin.add(0, 0, 3));
         tick(level, pet);
         check(pet.getTarget() == close, "Guard displaced a valid target");
         check(level.getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(20),
            shot -> shot.getOwner() == shooter).isEmpty(), "Ignored disabled barrage");
         fairy.getFairyState().setBarrageAttackEnabled(true);
         tick(level, pet);
         tick(level, pet);
         var shots = level.getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(20), shot -> shot.getOwner() == shooter);
         spawned.addAll(shots);
         check(!shots.isEmpty(), "Fairy never fired before the first attack, distance=" + pet.distanceTo(close)
            + " los=" + pet.hasLineOfSight(close) + " target=" + pet.getTarget() + " AI=" + !pet.isNoAi()
            + " other shots=" + level.getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(24)).size());
         fairy.getFairyState().setBarrageAttackEnabled(false);
         close.discard();
         tick(level, pet);
         check(pet.getTarget() == distant, "Failed to intercept remaining threat");
         distant.discard();
         piglin.getBrain().setMemory(MemoryModuleType.ATTACK_TARGET, owner);
         tick(level, pet);
         check(pet.getTarget() == piglin, "Failed to intercept Brain attack target");
         check(owner.getLastHurtByMob() == null && owner.getLastHurtMob() == null, "Test relied on past damage");
         System.out.println("FAIRY_GUARD_REGRESSION_PASS: early defense, allies, range, passivity, suppression, priority and Brain");
      } finally {
         FairySuppressionZone.release(owner);
         for (Entity entity : spawned) entity.discard();
      }
   }

   // Hold the pet still while its usual server tick runs. This keeps 10.00/10.01 checks exact.
   private static void observe(ServerLevel level, TamableAnimal pet) {
      for (int i = 0; i < 4; i++) {
         pet.setNoAi(true);
         pet.setDeltaMovement(Vec3.ZERO);
         level.tickNonPassenger(pet);
      }
   }

   private static void verifyRadius(ServerLevel level, Vec3 center) {
      Player owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RadiusOwner"));
      List<Entity> spawned = new ArrayList<>();
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      Mob mob = EntityType.ZOMBIE.create(level);
      try {
         add(level, spawned, owner, center);
         pet.setTame(true);
         pet.setOwnerUUID(owner.getUUID());
         pet.setNoGravity(true);
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         add(level, spawned, pet, center.add(6, 0, 0));
         add(level, spawned, mob, center.add(10.01, 0, 0));

         owner.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(FairySpellbook.ARCANE_CANDY.get()));
         observe(level, pet);
         check(owner.getUUID().equals(fairy.getTemptingPlayer()), "Missing off-hand temptation");
         owner.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
         observe(level, pet);
         check(fairy.getTemptingPlayer() == null, "Kept obsolete item holder");

         mob.setTarget(owner);
         observe(level, pet);
         check(pet.getTarget() == null, "Attacker outside owner's 10 blocks was near fairy");
         mob.setPos(center.add(-4.01, 0, 0));
         mob.setTarget(pet);
         check(mob.getTarget() == pet, "Missing self threat");
         observe(level, pet);
         check(pet.getTarget() == null, "Attacker outside fairy's 10 blocks was near owner");
         mob.setPos(pet.position().add(6, 8.01, 0));
         observe(level, pet);
         check(pet.getTarget() == null, "Guard range was not spherical");
         mob.setPos(pet.position().add(6, 8, 0));
         observe(level, pet);
         check(pet.getTarget() == mob, "Fairy failed to defend itself at exactly 10 blocks");
         fairy.clearTarget();
         mob.setTarget(owner);
         mob.setPos(center.add(-10, 0, 0));
         observe(level, pet);
         check(pet.getTarget() == mob, "Failed to defend owner at exactly 10 blocks");
         mob.setPos(center.add(-16, 0, 0));
         for (int i = 0; i < 12; i++) observe(level, pet);
         check(pet.getTarget() == mob, "Lost a still-hostile target while pursuing beyond ten blocks");
         mob.setTarget(null);
         for (int i = 0; i < 6; i++) observe(level, pet);
         check(pet.getTarget() == mob, "Dropped a guard target on brief interruption");
         mob.setTarget(pet);
         observe(level, pet);
         mob.setTarget(null);
         for (int i = 0; i < 6; i++) observe(level, pet);
         check(pet.getTarget() == mob, "Renewed intent did not restart the grace interval");
         for (int i = 0; i < 5; i++) observe(level, pet);
         check(pet.getTarget() == null, "Non-hostile guard target persisted indefinitely");
         System.out.println("FAIRY_INTENT_PASS: offhand, cache invalidation, continuing pursuit, brief and sustained disengagement");
         mob.setTarget(owner);
         mob.setPos(center.add(28, 0, 0));
         observe(level, pet);
         check(pet.getTarget() == null, "Long-range threat preempted");
         check(pet.hurt(level.damageSources().mobAttack(mob), 1), "Self damage did not land");
         check(pet.getTarget() == mob, "Self retaliation restricted to 10 blocks");
         fairy.clearTarget();
         owner.setLastHurtByMob(mob);
         observe(level, pet);
         check(pet.getTarget() == mob, "Owner retaliation restricted to 10 blocks");
         fairy.clearTarget();
         mob.setPos(center.add(49, 0, 0));
         observe(level, pet);
         check(pet.getTarget() == null, "Owner retaliation exceeded old pursuit range");
         System.out.println("FAIRY_RADIUS_PASS: victim-specific 10.00/10.01, vertical, self and owner retaliation at 22/28, 49 rejected");
      } finally {
         for (Entity entity : spawned) entity.discard();
      }
   }

   private static void tick(ServerLevel level, Entity pet) {
      for (int i = 0; i < 4; i++) level.tickNonPassenger(pet);
   }

   private static void add(ServerLevel level, List<Entity> spawned, Entity entity, Vec3 pos) {
      entity.setPos(pos);
      check(level.addFreshEntity(entity), "Failed to add " + entity);
      spawned.add(entity);
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
