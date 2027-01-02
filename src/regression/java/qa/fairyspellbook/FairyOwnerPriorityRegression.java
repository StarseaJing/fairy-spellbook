package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Only the pet is ticked. Each owner hit record is deliberately left in place after use. */
final class FairyOwnerPriorityRegression {
   static void verify(ServerLevel level) {
      BlockPos center = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 48);
      Vec3 origin = Vec3.atBottomCenterOf(center);
      Player owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "AssistOwner"));
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      Mob blocked = EntityType.ZOMBIE.create(level);
      Mob attacked = EntityType.ZOMBIE.create(level);
      Mob attacker = EntityType.SKELETON.create(level);
      List<BlockPos> wall = new ArrayList<>();
      try {
         for (int y = 0; y < 4; y++) {
            for (int z = -1; z <= 1; z++) {
               BlockPos pos = center.offset(4, y, z);
               check(level.getBlockState(pos).is(Blocks.AIR), "Owner priority test space occupied");
               check(level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2), "Cannot place sight blocker");
               wall.add(pos);
            }
         }
         owner.setPos(origin);
         pet.setTame(true);
         pet.setOwnerUUID(owner.getUUID());
         pet.setNoGravity(true);
         pet.setPos(origin.add(1, 0, 0));
         fairy.getFairyState().setAutoAttackEnabled(false);
         fairy.getFairyState().setBarrageAttackEnabled(false);
         blocked.setPos(origin.add(7, 0, 0));
         attacked.setPos(origin.add(0, 0, 2));
         attacker.setPos(origin.add(-2, 0, 1));
         for (Entity entity : List.of(owner, pet, blocked, attacked, attacker)) {
            check(level.addFreshEntity(entity), "Cannot spawn priority test entity");
         }
         check(pet.getOwner() == owner && !pet.hasLineOfSight(blocked)
            && pet.hasLineOfSight(attacker) && pet.hasLineOfSight(attacked), "Invalid priority geometry");

         owner.setLastHurtByMob(attacker);
         owner.tickCount += 210;
         observe(level, pet, owner, 4);
         check(pet.getTarget() == null, "Expired owner hit acquired a target");
         pet.setTarget(blocked);
         observe(level, pet, owner, 4);
         check(pet.getTarget() == blocked, "Missing initial target behind wall");

         owner.setLastHurtMob(attacked);
         observe(level, pet, owner, 4);
         check(pet.getTarget() == attacked, "Did not assist owner's new attack");
         pet.setTarget(blocked);
         observe(level, pet, owner, 8);
         check(pet.getTarget() == blocked, "Already consumed owner attack overrode an external target");

         owner.setLastHurtByMob(attacker);
         observe(level, pet, owner, 4);
         check(pet.getTarget() == attacker, "New incoming hit lost to blocked target or older outgoing hit");
         observe(level, pet, owner, 8);
         check(pet.getTarget() == attacker, "Old outgoing record reclaimed target");
         for (int tick = 0; tick < 8; tick++) {
            pet.setTarget(blocked);
            observe(level, pet, owner, 1);
            check(pet.getTarget() == blocked, "Repeated taunt fought a stale owner record on tick " + tick);
         }
         check(owner.getLastHurtMob() == attacked && owner.getLastHurtByMob() == attacker,
            "Fairy consumed the player's vanilla combat history globally");
         attacker.setTarget(owner);
         observe(level, pet, owner, 4);
         check(pet.getTarget() == attacker, "Visible close threat lost to an obstructed target");
         System.out.println("FAIRY_OWNER_PRIORITY_PASS: owner attack/hurt, blocked target, expiry, external taunt and visible threat");
      } finally {
         for (Entity entity : List.of(blocked, attacked, attacker, pet, owner)) entity.discard();
         for (BlockPos pos : wall) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
      }
   }

   private static void observe(ServerLevel level, TamableAnimal pet, Player owner, int ticks) {
      for (int i = 0; i < ticks; i++) {
         // Suppress movement only, preserving server-side target logic and the same sight lines.
         pet.setNoAi(true);
         pet.setDeltaMovement(Vec3.ZERO);
         owner.tickCount++;
         level.tickNonPassenger(pet);
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) throw new AssertionError(message);
   }
}
