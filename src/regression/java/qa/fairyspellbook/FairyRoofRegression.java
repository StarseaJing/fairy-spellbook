package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** A direct approach ends at the middle of a solid roof, over 30 blocks from any exit. */
final class FairyRoofRegression {
   private static final int RADIUS = 30;
   private static final int LIMIT = 640;

   static void verify(ServerLevel level) {
      BlockPos center = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 48);
      List<BlockPos> placed = new ArrayList<>();
      try {
         // Load the skirt as well. The production navigator must never load chunks to find exits.
         for (int x = (center.getX() - 40) >> 4; x <= (center.getX() + 40) >> 4; x++) {
            for (int z = (center.getZ() - 40) >> 4; z <= (center.getZ() + 40) >> 4; z++) {
               level.getChunk(x, z);
            }
         }
         for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
               if (x * x + z * z > RADIUS * RADIUS) continue;
               BlockPos pos = center.offset(x, 0, z);
               check(level.getBlockState(pos).is(Blocks.AIR), "Roof test space occupied at " + pos);
               check(level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2), "Cannot build roof at " + pos);
               placed.add(pos);
            }
         }
         Vec3 origin = Vec3.atBottomCenterOf(center);
         for (boolean combat : new boolean[]{true, false}) {
            run(level, origin, combat, true, false);
            run(level, origin, combat, false, false);
         }
         run(level, origin, true, true, true);
         System.out.println("FAIRY_ROOF_REGRESSION_PASS: radius 30, combat and follow both ways, moving target");
      } finally {
         for (BlockPos pos : placed) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
      }
   }

   private static void run(ServerLevel level, Vec3 origin, boolean combat, boolean up, boolean moving) {
      String scenario = (combat ? "COMBAT" : "FOLLOW") + (up ? "_UP" : "_DOWN") + (moving ? "_MOVING" : "");
      Vec3 below = origin.add(0, -4, 0);
      Vec3 above = origin.add(0, 1, 0);
      Vec3 start = up ? below : above;
      Vec3 end = up ? above : below;
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      Entity owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "RoofOwner"));
      Mob target = combat ? EntityType.IRON_GOLEM.create(level) : null;
      double farthest = 0;
      try {
         // In combat the player remains on the starting side, otherwise the owner is the goal.
         owner.setPos(combat ? start.add(2, 0, 0) : end);
         check(level.addFreshEntity(owner), "Cannot add roof owner");
         pet.setOwnerUUID(owner.getUUID());
         pet.setTame(true);
         pet.setNoGravity(true);
         pet.setPos(start);
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         check(level.addFreshEntity(pet) && pet.getOwner() == owner, "Cannot resolve roof owner");
         if (combat) {
            target.setPos(end);
            target.setNoAi(true);
            check(level.addFreshEntity(target) && fairy.respondToAttack(target), "Cannot acquire roof target");
         }
         Entity goal = combat ? target : owner;
         check(!pet.hasLineOfSight(goal), scenario + " not obstructed");
         for (int tick = 1; tick <= LIMIT; tick++) {
            // A fast airborne mob circles above the roof while the fairy finds and rounds the rim.
            if (moving) target.setPos(end.add(8 * Math.sin(tick * 0.0525), 0, 8 * Math.cos(tick * 0.0525)));
            Vec3 previous = pet.position();
            level.tickNonPassenger(pet);
            Vec3 relative = pet.position().subtract(origin);
            farthest = Math.max(farthest, relative.horizontalDistance());
            check(pet.position().distanceToSqr(previous) < 1, scenario + " jumped from "
               + previous.subtract(origin) + " to " + relative + " tick=" + tick);
            check(level.noCollision(pet, pet.getBoundingBox().deflate(1.0e-6)), scenario + " clipped at " + relative);
            check(!combat || pet.getTarget() == target, scenario + " lost target at " + relative);
            if (pet.distanceTo(goal) <= (combat ? 8 : 4) && pet.hasLineOfSight(goal)) {
               check(farthest >= RADIUS - 0.5, scenario + " did not fly around the edge");
               System.out.println("FAIRY_ROOF_PASS " + scenario + " ticks=" + tick
                  + " radius=" + farthest + " final=" + relative);
               return;
            }
         }
         throw new AssertionError(scenario + " stuck after " + LIMIT + " ticks, radius=" + farthest
            + " position=" + pet.position().subtract(origin) + " velocity=" + pet.getDeltaMovement());
      } finally {
         if (target != null) target.discard();
         pet.discard();
         owner.discard();
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
