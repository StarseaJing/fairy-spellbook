// Adapted from Touhou Little Maid: Spell, Copyright (c) DreamCat, MIT (see META-INF/LICENSE).
package cn.blockforge.generated.fairyspellbook.api;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** 服务端主线程 API。按世界隔离，值只记录 UUID 和坐标，不持有实体或世界引用。 */
public final class FairySuppressionZone {
   private static final int EXPIRY_TICKS = 40;
   private static final Map<ServerLevel, Zones> LEVELS = new WeakHashMap<>();

   private FairySuppressionZone() {}

   /** 以登记者所在位置为球心。持续存在的区域应每 tick 续期。 */
   public static void refresh(Entity owner, double radius) {
      if (owner.level() instanceof ServerLevel level) {
         LEVELS.computeIfAbsent(level, ignored -> new Zones())
            .refresh(owner.getUUID(), owner.position(), radius, level.getGameTime());
      }
   }

   public static void release(Entity owner) {
      if (owner.level() instanceof ServerLevel level) {
         Zones zones = LEVELS.get(level);
         if (zones != null) {
            zones.release(owner.getUUID());
         }
      }
   }

   public static boolean suppresses(@Nullable Entity entity) {
      if (entity == null || !(entity.level() instanceof ServerLevel level)) {
         return false;
      }
      Zones zones = LEVELS.get(level);
      return zones != null && zones.contains(entity.position(), level.getGameTime());
   }

   private record Zone(Vec3 center, double radiusSqr, long refreshed) {}

   static final class Zones {
      private final Map<UUID, Zone> entries = new HashMap<>();
      private long lastSweep = Long.MIN_VALUE;

      void refresh(UUID id, Vec3 center, double radius, long now) {
         if (!Double.isFinite(radius) || radius < 0) {
            throw new IllegalArgumentException("Invalid suppression radius: " + radius);
         }
         sweep(now);
         entries.put(id, new Zone(center, radius * radius, now));
      }

      void release(UUID id) {
         entries.remove(id);
      }

      boolean contains(Vec3 position, long now) {
         sweep(now);
         for (Zone zone : entries.values()) {
            if (zone.center.distanceToSqr(position) <= zone.radiusSqr) {
               return true;
            }
         }
         return false;
      }

      private void sweep(long now) {
         if (!entries.isEmpty() && now != lastSweep) {
            lastSweep = now;
            entries.values().removeIf(zone -> now - zone.refreshed > EXPIRY_TICKS);
         }
      }
   }
}
