package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

final class FairyVehicleRegression {
   static void verify(ServerLevel level) {
      Vec3 point = Vec3.atCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 24));
      for (EntityType<?> type : List.of(EntityType.BOAT, EntityType.MINECART)) {
         checkBoarding(level, point, type, false);
         checkBoarding(level, point, type, true);
      }
      System.out.println("FAIRY_VEHICLE_PASS: boat and moving minecart, tame, ownerless and forced mount");
   }

   private static void checkBoarding(ServerLevel level, Vec3 point, EntityType<?> type, boolean tame) {
      TamableAnimal fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      Entity vehicle = type.create(level);
      try {
         if (tame) {
            fairy.setTame(true);
            fairy.setOwnerUUID(UUID.randomUUID());
         }
         fairy.setNoGravity(true);
         fairy.setPos(point);
         vehicle.setPos(point);
         vehicle.setNoGravity(true);
         if (type == EntityType.MINECART) vehicle.setDeltaMovement(0.3, 0, 0);
         if (!level.addFreshEntity(fairy) || !level.addFreshEntity(vehicle)) throw new AssertionError("Spawn failed");

         // Let the vehicle's own collision handling attempt to pick up the fairy.
         level.tickNonPassenger(vehicle);
         if (!tame) {
            if (fairy.getVehicle() != vehicle) throw new AssertionError("Ownerless control was not picked up by " + type);
         } else {
            if (fairy.isPassenger() || fairy.startRiding(vehicle)) throw new AssertionError("Tamed fairy boarded " + type);
            if (!fairy.startRiding(vehicle, true) || fairy.getVehicle() != vehicle) throw new AssertionError("Forced mount rejected for " + type);
         }
      } finally {
         fairy.discard();
         vehicle.discard();
      }
   }
}
