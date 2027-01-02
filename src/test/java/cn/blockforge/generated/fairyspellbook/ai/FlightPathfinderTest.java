package cn.blockforge.generated.fairyspellbook.ai;

import java.util.List;
import java.util.function.BiPredicate;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightPathfinderTest {
   @Test void goesAroundSideWallFromOffGridPositionAtNegativeCoordinates() {
      var room = room(new AABB(-7, -64, -2, -1, -63, 3),
         new AABB(-4, -64, 0, -3, -61, 3));
      var path = route(new Vec3(-6.7, -63.6, 1.4), new Vec3(-1.5, -63.5, 1.5), room);
      assertTrue(path.stream().anyMatch(point -> point.z < 0));
   }

   @Test void climbsOverWallWhenThereIsNoHorizontalExit() {
      var room = room(new AABB(0, 0, 0, 7, 3, 1),
         new AABB(3, 0, 0, 4, 2, 1));
      var path = route(new Vec3(0.5, 0.5, 0.5), new Vec3(6.5, 0.5, 0.5), room);
      assertTrue(path.stream().anyMatch(point -> point.y >= 2));
   }

   @Test void descendsIntoExactlyFairyHeightOpeningAboveBottomSlab() {
      var room = room(new AABB(0, 0.5, 0, 7, 4, 1),
         new AABB(3, 0, 0, 4, 0.5, 1), new AABB(3, 2, 0, 4, 6, 1));
      var path = route(new Vec3(0.5, 3, 0.5), new Vec3(6.5, 3, 0.5), room);
      assertTrue(path.stream().anyMatch(point -> point.y == 0.5));
   }

   @Test void backsOutOfDeadEndBeforeApproachingOwner() {
      var room = room(new AABB(0, 0, 0, 7, 0.6, 5),
         new AABB(3, 0, 0, 4, 3, 4), new AABB(1, 0, 2, 3, 3, 3));
      var path = route(new Vec3(2.5, 0.5, 1.5), new Vec3(6.5, 0.5, 1.5), room);
      assertTrue(path.stream().anyMatch(point -> point.x < 1));
      assertTrue(path.stream().anyMatch(point -> point.z > 4));
   }

   @Test void rejectsGapTooShortForTheFairysBody() {
      var room = room(new AABB(0, 0, 0, 7, 2, 1),
         new AABB(3, 1.4375, 0, 4, 4, 1));
      var path = search(new Vec3(0.5, 0, 0.5), new Vec3(6.5, 0, 0.5), room);
      assertTrue(path.stream().allMatch(point -> point.x < 3));
   }

   @Test void sealedStartDoesNotInventProgress() {
      Vec3 start = new Vec3(0.5, 1, 0.5);
      assertTrue(search(start, new Vec3(5.5, 1, 0.5),
         (a, b) -> a.equals(start) && b.equals(start)).isEmpty());
   }

   @Test void crossesWidePlatformBothWaysWhenOneEdgeIsOpen() {
      // 东、南、北都是封墙，必须先向西飞出三十多格才能换层。
      var arena = room(new AABB(-38, -7, -10, 20, 6, 10), new AABB(-30, 0, -20, 30, 1, 20));
      Vec3 below = new Vec3(0.5, -3, 0.5), above = new Vec3(1.5, 1.25, 0.5);
      for (var start : List.of(below, above)) {
         Vec3 end = start.equals(below) ? above : below;
         var path = route(start, end, arena);
         assertTrue(path.stream().anyMatch(p -> p.x < -30));
         assertEquals(end, path.get(path.size() - 1));
      }
   }

   @Test void blockedReturnLegIsNotAcceptedAsAnExit() {
      // 边缘能换层，但目标在封闭的房间内。不能将墙后的目标直接拼进路线。
      var arena = room(new AABB(-40, -5, -5, 40, 4, 5), new AABB(-30, 0, -10, 30, 1, 10),
         new AABB(-25, 1, -10, -24, 8, 10), new AABB(24, 1, -10, 25, 8, 10));
      Vec3 goal = new Vec3(0.5, 1.5, 0.5);
      var path = search(new Vec3(0.5, -3, 0.5), goal, arena);
      assertTrue(path.stream().allMatch(point -> point.y < 0));
   }

   @Test void infiniteWallSplitsWorkAcrossTicksAndStopsSearching() {
      var finder = new FlightPathfinder(new Vec3(0.5, 1, 0.5), new Vec3(6.5, 1, 0.5));
      BiPredicate<Vec3, Vec3> sameSide = (a, b) -> a.x < 3 && b.x < 3;
      assertNull(finder.advance(sameSide), "An unbounded search must yield to the next tick");
      var path = finish(finder, sameSide);
      assertTrue(path.stream().allMatch(point -> point.x < 3));
   }

   private static List<Vec3> route(Vec3 start, Vec3 end, BiPredicate<Vec3, Vec3> canFly) {
      assertFalse(canFly.test(start, end), "The obstacle must block the direct flight");
      var path = search(start, end, canFly);
      assertFalse(path.isEmpty());
      Vec3 last = path.get(path.size() - 1);
      assertTrue(canFly.test(last, end), () -> "No clear final approach from " + last + " to " + end);
      return path;
   }

   private static List<Vec3> search(Vec3 start, Vec3 end, BiPredicate<Vec3, Vec3> canFly) {
      var path = finish(new FlightPathfinder(start, end), canFly);
      Vec3 previous = start;
      for (Vec3 point : path) {
         assertTrue(canFly.test(previous, point), "Blocked segment " + previous + " -> " + point);
         previous = point;
      }
      return path;
   }

   private static List<Vec3> finish(FlightPathfinder finder, BiPredicate<Vec3, Vec3> canFly) {
      for (int tick = 0; tick < 256; tick++) {
         var path = finder.advance(canFly);
         if (path != null) return path;
      }
      return fail("Search did not terminate within the tick budget");
   }

   // 将障碍物按 0.6 × 1.5 的妖精碰撞箱扩展，检查脚部沿整段移动时是否穿墙。允许恰好贴面。
   private static BiPredicate<Vec3, Vec3> room(AABB feetBounds, AABB... blocks) {
      for (int i = 0; i < blocks.length; i++) {
         blocks[i] = blocks[i].inflate(0.3, 0, 0.3).expandTowards(0, -1.5, 0).deflate(1.0e-6);
      }
      return (a, b) -> {
         if (!feetBounds.contains(a) || !feetBounds.contains(b)) return false;
         for (AABB block : blocks) {
            if (block.contains(a) || block.contains(b) || block.clip(a, b).isPresent()) return false;
         }
         return true;
      };
   }
}
