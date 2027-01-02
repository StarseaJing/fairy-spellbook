package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** A sealed 1x2 corridor or 1x1 shaft, with no way around the tested block. */
final class FairyDoorRegression {
   private enum Scenario { FOLLOW, DASH, WANDER, UP, DOWN, REOPEN, OCCUPIED, OPEN, IRON }

   static void verify(ServerLevel level) {
      BlockPos gate = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 32);
      for (Scenario scenario : Scenario.values()) run(level, gate, scenario);
      System.out.println("FAIRY_DOOR_PASS: follow, dash, wander, vertical trapdoors, previously open and iron doors");
   }

   private static void run(ServerLevel level, BlockPos gate, Scenario scenario) {
      boolean vertical = scenario == Scenario.UP || scenario == Scenario.DOWN
         || scenario == Scenario.REOPEN || scenario == Scenario.OCCUPIED;
      boolean iron = scenario == Scenario.IRON;
      boolean initiallyOpen = scenario == Scenario.OPEN;
      boolean wander = scenario == Scenario.WANDER;
      int sign = scenario == Scenario.DOWN ? -1 : 1;
      List<BlockPos> placed = new ArrayList<>();
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      // This test advances only the pet. The 1.20.1 server tick stays constant throughout.
      if (((level.getServer().getTickCount() + pet.getId()) & 1) != 0) {
         fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         pet = fairy;
      }
      Entity owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "DoorOwner"));
      Mob enemy = scenario == Scenario.DASH ? EntityType.ZOMBIE.create(level) : null;
      Mob bystander = scenario == Scenario.OCCUPIED ? EntityType.COW.create(level) : null;
      try {
         build(level, gate, placed, vertical);
         Block material = vertical ? Blocks.OAK_TRAPDOOR : iron ? Blocks.IRON_DOOR : Blocks.OAK_DOOR;
         BlockState door = material.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST)
            .setValue(BlockStateProperties.OPEN, initiallyOpen);
         if (vertical) {
            place(level, gate, door.setValue(BlockStateProperties.HALF, sign > 0 ? Half.BOTTOM : Half.TOP), placed);
         } else {
            place(level, gate, door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER), placed);
            place(level, gate.above(), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER), placed);
         }
         Vec3 center = Vec3.atBottomCenterOf(gate);
         Vec3 start = vertical ? center.add(0, -8 * sign, 0) : center.add(-8, 0.25, 0);
         Vec3 end = vertical ? center.add(0, 8 * sign, 0) : center.add(8, 0, 0);
         owner.setPos(enemy == null && !wander ? end : center.add(-6, 0, 0));
         check(level.addFreshEntity(owner), "Cannot add door test owner");
         pet.setOwnerUUID(owner.getUUID());
         pet.setTame(true);
         pet.setNoGravity(true);
         pet.setPos(start);
         fairy.setBehaviour(wander ? FairyState.BEHAVIOUR_WANDER : FairyState.BEHAVIOUR_FOLLOW);
         FairyState state = fairy.getFairyState();
         state.setAutoAttackEnabled(false);
         state.setBarrageAttackEnabled(false);
         if (wander) {
            state.setWanderRadius(4);
            // The return-to-center destination is one block above the stored center.
            state.setWanderCenter(end.x, end.y - 0.75, end.z);
         }
         check(level.addFreshEntity(pet) && pet.getOwner() == owner, "Cannot resolve door test owner");
         if (enemy != null) {
            enemy.setNoAi(true);
            enemy.setPos(end);
            check(level.addFreshEntity(enemy) && fairy.respondToAttack(enemy), "Cannot start dash");
            state.setStance(FairyState.STANCE_DASH, level.getGameTime() + 240);
         }

         if (bystander != null) {
            bystander.setPos(center.add(0, 0.1875, 0));
            check(level.addFreshEntity(bystander), "Cannot place bystander on hatch");
         }
         boolean slammed = false;
         int firstOpen = -1, crossed = -1;
         for (int tick = 1; tick <= (iron ? 60 : 240); tick++) {
            // Also test iron at arm's length, even if navigation rejected it at a distance.
            if (iron && tick == 31) pet.setPos(center.add(-1.25, 0.25, 0));
            Vec3 before = pet.position();
            if (scenario == Scenario.REOPEN && !slammed && before.y - center.y > -0.75) {
               check(level.getBlockState(gate).getValue(BlockStateProperties.OPEN), "Not inside an open hatch");
               level.setBlock(gate, level.getBlockState(gate).setValue(BlockStateProperties.OPEN, false), 2);
               slammed = true;
            }
            if (bystander != null && tick == 45) bystander.discard();
            level.tickNonPassenger(pet);
            Vec3 delta = pet.position().subtract(center);
            double advance = vertical ? delta.y * sign : delta.x;
            BlockState current = level.getBlockState(gate);
            check(current.is(material), scenario + " removed its gate");
            boolean open = current.getValue(BlockStateProperties.OPEN);
            if (!vertical) {
               BlockState upper = level.getBlockState(gate.above());
               check(upper.is(material) && upper.getValue(BlockStateProperties.OPEN) == open, scenario + " mismatched door halves");
            }
            check(pet.position().distanceTo(before) < 1.0, scenario + " jumped at " + delta);
            check(level.noCollision(pet, pet.getBoundingBox().deflate(1e-6)), scenario + " clipped into gate at " + delta);
            if (iron) {
               check(!open && advance < 0, "Iron door was opened or bypassed");
               continue;
            }
            if (initiallyOpen) check(open, "Fairy closed an already open door");
            if (bystander != null && tick < 45) check(!open, "Fairy removed support from under a mob");
            if (open && firstOpen < 0) {
               check(initiallyOpen || before.distanceTo(Vec3.atCenterOf(gate)) <= 4, scenario + " opened a distant gate at " + delta);
               firstOpen = tick;
            }
            if (advance >= 2.5 && crossed < 0) crossed = tick;
            if (crossed >= 0 && tick >= crossed + 40 && open == initiallyOpen && firstOpen > 0) {
               if (scenario == Scenario.REOPEN) check(slammed, "Hatch was never closed during transit");
               System.out.println("FAIRY_DOOR_CASE " + scenario + " opened=" + firstOpen + " crossed=" + crossed + " checked=" + tick);
               return;
            }
         }
         if (!iron) throw new AssertionError(scenario + " failed at " + pet.position().subtract(center)
            + " opened=" + firstOpen + " crossed=" + crossed + " state=" + level.getBlockState(gate));
      } finally {
         if (bystander != null) bystander.discard();
         if (enemy != null) enemy.discard();
         pet.discard();
         owner.discard();
         for (int i = placed.size() - 1; i >= 0; i--) level.setBlock(placed.get(i), Blocks.AIR.defaultBlockState(), 18);
      }
   }

   private static void build(ServerLevel level, BlockPos center, List<BlockPos> placed, boolean shaft) {
      int xLimit = shaft ? 1 : 10;
      int bottom = shaft ? -10 : -1;
      int top = shaft ? 11 : 2;
      for (int x = -xLimit; x <= xLimit; x++) {
         for (int y = bottom; y <= top; y++) {
            for (int z = -1; z <= 1; z++) {
               BlockPos pos = center.offset(x, y, z);
               check(level.getBlockState(pos).is(Blocks.AIR), "Occupied door test cell " + pos);
               if (Math.abs(x) == xLimit || y == bottom || y == top || z != 0) {
                  place(level, pos, Blocks.STONE.defaultBlockState(), placed);
               }
            }
         }
      }
   }

   private static void place(ServerLevel level, BlockPos pos, BlockState state, List<BlockPos> placed) {
      // Install both door halves before any shape updates can invalidate them.
      check(level.setBlock(pos, state, 18), "Cannot place " + state + " at " + pos);
      placed.add(pos);
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
