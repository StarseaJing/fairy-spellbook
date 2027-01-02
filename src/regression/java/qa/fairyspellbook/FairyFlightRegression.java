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

/** Invoked by the Forge dedicated-server regression probe with the remapped mod installed. */
final class FairyFlightRegression {
   private enum Scenario { FOLLOW, CLOSE_FOLLOW, DASH, ORBIT, CHANGED_WALL, SLAB, RETREAT }

   static void verify(ServerLevel level) {
      BlockPos center = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 32);
      List<BlockPos> placed = new ArrayList<>();
      try {
         // The chamber is closed on all six sides. The only route passes through a high
         // 1x2 opening on the right, then a low 1x2 opening on the left.
         for (int x = -7; x <= 7; x++) {
            for (int y = 0; y <= 7; y++) {
               for (int z = -4; z <= 4; z++) {
                  BlockPos pos = center.offset(x, y, z);
                  check(level.getBlockState(pos).is(Blocks.AIR), "Flight arena is occupied at " + pos);
                  boolean shell = Math.abs(x) == 7 || y == 0 || y == 7 || Math.abs(z) == 4;
                  boolean first = x == -2 && !(z == 2 && (y == 5 || y == 6));
                  boolean second = x == 1 && !(z == -2 && (y == 1 || y == 2));
                  if (shell || first || second) {
                     check(level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2), "Cannot build " + pos);
                     placed.add(pos);
                  }
               }
            }
         }
         for (Scenario scenario : Scenario.values()) run(level, center, scenario);
         System.out.println("FAIRY_FLIGHT_REGRESSION_PASS: follow, close follow, melee dash, ranged sight, changed wall, half slab and retreat");
      } finally {
         for (BlockPos pos : placed) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
      }
   }

   private static void run(ServerLevel level, BlockPos center, Scenario scenario) {
      boolean close = scenario == Scenario.CLOSE_FOLLOW;
      boolean retreat = scenario == Scenario.RETREAT;
      boolean combat = scenario == Scenario.DASH || scenario == Scenario.ORBIT || retreat;
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      Entity owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "FlightOwner"));
      Mob target = combat ? EntityType.IRON_GOLEM.create(level) : null;
      Vec3 origin = Vec3.atLowerCornerOf(center);
      try {
         if (scenario == Scenario.SLAB) {
            // The lower passage is now exactly 1.5 blocks high, matching the adult fairy.
            level.setBlock(center.offset(1, 1, -2), Blocks.STONE_SLAB.defaultBlockState(), 2);
         }
         owner.setPos(origin.add(close ? 3.5 : 5.5, 3.25, combat ? 2.5 : 0.5));
         check(level.addFreshEntity(owner), "Cannot add flight owner");
         pet.setOwnerUUID(owner.getUUID());
         pet.setTame(true);
         pet.setNoGravity(true);
         pet.setPos(origin.add(retreat ? 3.5 : close ? 0.5 : -5.5, 3.25, 0.5));
         fairy.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         check(level.addFreshEntity(pet) && pet.getOwner() == owner, "Flight pet cannot resolve owner");
         if (combat) {
            target.setPos(origin.add(5.5, 3.25, 0.5));
            check(level.addFreshEntity(target) && fairy.respondToAttack(target), "Cannot engage flight target");
            if (scenario == Scenario.DASH) fairy.getFairyState().setStance(FairyState.STANCE_DASH, level.getGameTime() + 80);
            if (retreat) fairy.getFairyState().setStance(FairyState.STANCE_RETREAT, level.getGameTime() + 40);
         }
         Entity destination = combat ? target : owner;
         check(pet.hasLineOfSight(destination) == retreat, scenario + " wrong initial sight");
         int limit = retreat ? 40 : scenario == Scenario.DASH ? 80 : 180;
         boolean changed = false;
         for (int tick = 1; tick <= limit; tick++) {
            // Shut the low opening and make a new one above it once the fairy is in flight.
            if (scenario == Scenario.CHANGED_WALL && !changed && pet.getX() - origin.x > -4.5) {
               for (int dy = 1; dy <= 2; dy++) {
                  level.setBlock(center.offset(1, dy, -2), Blocks.STONE.defaultBlockState(), 2);
                  level.setBlock(center.offset(1, dy + 3, 2), Blocks.AIR.defaultBlockState(), 2);
               }
               owner.setPos(origin.add(5.5, 4.25, -2.5));
               changed = true;
            }
            Vec3 previous = pet.position();
            // Use the installed entity's normal goal selector, travel and block collision.
            level.tickNonPassenger(pet);
            Vec3 pos = pet.position().subtract(origin);
            check(pet.position().distanceTo(previous) < 1.0, scenario + " jumped at " + pos);
            check(level.noCollision(pet, pet.getBoundingBox().deflate(1.0e-6)), scenario + " clipped a block at " + pos);
            check(!combat || pet.getTarget() == target, scenario + " dropped its target at " + pos);
            boolean arrived = switch (scenario) {
               case FOLLOW, CLOSE_FOLLOW, SLAB -> pos.x >= 2.0 && pet.distanceTo(owner) <= 4.0;
               case CHANGED_WALL -> changed && pos.x >= 2.0 && pet.distanceTo(owner) <= 4.0;
               case RETREAT -> pos.x > 2.0 && pet.position().subtract(target.position()).horizontalDistance() > 3.6;
               case DASH -> pos.x >= 2.0 && pet.distanceTo(target) <= 3.5;
               case ORBIT -> pos.x > -1.0 && pet.distanceTo(target) <= 8.0;
            };
            if (arrived && pet.hasLineOfSight(destination)) {
               System.out.println("FAIRY_FLIGHT_PASS " + scenario + " ticks=" + tick + " position=" + pos);
               return;
            }
         }
         throw new AssertionError(scenario + " stuck after " + limit + " ticks at " + pet.position().subtract(origin)
            + " with velocity " + pet.getDeltaMovement() + ", sight=" + pet.hasLineOfSight(destination));
      } finally {
         if (scenario == Scenario.SLAB) level.setBlock(center.offset(1, 1, -2), Blocks.AIR.defaultBlockState(), 2);
         if (scenario == Scenario.CHANGED_WALL) {
            for (int dy = 1; dy <= 2; dy++) {
               level.setBlock(center.offset(1, dy, -2), Blocks.AIR.defaultBlockState(), 2);
               level.setBlock(center.offset(1, dy + 3, 2), Blocks.STONE.defaultBlockState(), 2);
            }
         }
         if (target != null) target.discard();
         pet.discard();
         owner.discard();
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
