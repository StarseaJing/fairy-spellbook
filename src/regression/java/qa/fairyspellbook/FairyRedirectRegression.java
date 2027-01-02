package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Repeat two competing target assignments in both orders, then remove the selected target. */
final class FairyRedirectRegression {
   static void verify(ServerLevel level) {
      BlockPos origin = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 36);
      for (int x = -2; x <= 2; x++) {
         for (int z = -1; z <= 1; z++) {
            level.getChunk((origin.getX() >> 4) + x, (origin.getZ() >> 4) + z);
         }
      }
      Vec3 center = Vec3.atBottomCenterOf(origin);
      run(level, center, 15);
      run(level, center, -15);
      System.out.println("FAIRY_REDIRECT_PASS: competing solid targets, mirrored approaches and retarget after removal");
   }

   private static void run(ServerLevel level, Vec3 center, int offset) {
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      // The server tick is fixed while tickNonPassenger advances only this entity.
      if (((level.getServer().getTickCount() + pet.getId()) & 1) != 0) {
         fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         pet = fairy;
      }
      Entity owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RedirectOwner"));
      Mob original = EntityType.IRON_GOLEM.create(level);
      Mob first = EntityType.SHULKER.create(level);
      Mob second = EntityType.SHULKER.create(level);
      try {
         owner.setPos(center.add(0, 0, 4));
         check(level.addFreshEntity(owner), "Cannot spawn owner");
         place(level, original, center.add(0, 0, -8));
         place(level, first, center.add(offset, 0, 0));
         place(level, second, center.add(-offset, 0, 0));
         pet.setOwnerUUID(owner.getUUID());
         pet.setTame(true);
         pet.setNoGravity(true);
         pet.setPos(center.add(0, 0.25, 0));
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         check(level.addFreshEntity(pet) && pet.getOwner() == owner, "Cannot resolve owner");
         check(first.canBeCollidedWith() && second.canBeCollidedWith(), "Expected solid targets");
         check(pet.hasLineOfSight(first) && pet.hasLineOfSight(second), "Target obscured");

         pet.setTarget(original);
         check(pet.getTarget() == original, "Cannot acquire original target");
         pet.setTarget(first);
         check(pet.getTarget() == first, "First redirect failed");
         fairy.getFairyState().setStance(FairyState.STANCE_DASH, level.getGameTime() + 240);
         approach(level, pet, first, second, original);
         first.discard();
         pet.setTarget(second);
         check(pet.getTarget() == second, "Removed target retained its lock");
         approach(level, pet, second, null, null);
      } finally {
         pet.discard();
         original.discard();
         first.discard();
         second.discard();
         owner.discard();
      }
   }

   private static void place(ServerLevel level, Mob mob, Vec3 point) {
      mob.setNoAi(true);
      mob.setPos(point);
      check(level.addFreshEntity(mob), "Cannot add target");
   }

   private static void approach(ServerLevel level, TamableAnimal pet, Mob chosen, Mob competitor, Mob previousTarget) {
      int stalled = 0;
      for (int tick = 0; tick < 100; tick++) {
         if (competitor != null && (tick & 1) == 0) {
            pet.setTarget(competitor);
            check(pet.getTarget() == chosen, "Competitor stole target before refresh");
         }
         pet.setTarget(chosen);
         if (previousTarget != null) pet.setTarget(previousTarget);
         if (competitor != null && (tick & 1) != 0) pet.setTarget(competitor);
         check(pet.getTarget() == chosen, "Competitor stole target after refresh");
         Vec3 previous = pet.position();
         level.tickNonPassenger(pet);
         check(pet.getTarget() == chosen, "Target lost during tick");
         check(level.noCollision(pet, pet.getBoundingBox().deflate(1e-6)), "Fairy clipped into solid target");
         double step = previous.distanceToSqr(pet.position());
         check(step < 1, "Unexpected jump during pursuit");
         if (pet.distanceTo(chosen) <= 3.5 && pet.hasLineOfSight(chosen)) {
            if (competitor == null || tick >= 32) return;
            stalled = 0;
         } else {
            stalled = step < 1e-6 ? stalled + 1 : 0;
            check(stalled < 8, "Stalled outside melee range");
         }
      }
      throw new AssertionError("Did not reach solid target, distance=" + pet.distanceTo(chosen));
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
