package cn.blockforge.generated.fairyspellbook.api;

import java.util.UUID;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FairySuppressionZoneTest {
   @Test void sphericalBoundaryAndExpiry() {
      var zones = new FairySuppressionZone.Zones();
      zones.refresh(UUID.randomUUID(), Vec3.ZERO, 5, 10);
      assertTrue(zones.contains(new Vec3(3, 4, 0), 50));
      assertFalse(zones.contains(new Vec3(3, 4, 1), 50));
      assertFalse(zones.contains(Vec3.ZERO, 51));
   }

   @Test void movingOwnerReplacesRatherThanAccumulatesZones() {
      var zones = new FairySuppressionZone.Zones();
      UUID id = UUID.randomUUID();
      Vec3 other = new Vec3(10, 0, 0);
      zones.refresh(id, Vec3.ZERO, 2, 0);
      zones.refresh(id, other, 2, 35);
      assertFalse(zones.contains(Vec3.ZERO, 35));
      assertTrue(zones.contains(other, 50));
      zones.release(id);
      assertFalse(zones.contains(other, 50));
   }

   @Test void overlapAndIndependentLevels() {
      var zones = new FairySuppressionZone.Zones();
      UUID first = UUID.randomUUID();
      zones.refresh(first, Vec3.ZERO, 2, 0);
      zones.refresh(UUID.randomUUID(), Vec3.ZERO, 1, 0);
      zones.release(first);
      assertTrue(zones.contains(Vec3.ZERO, 1));
      assertFalse(new FairySuppressionZone.Zones().contains(Vec3.ZERO, 1));
   }
}
