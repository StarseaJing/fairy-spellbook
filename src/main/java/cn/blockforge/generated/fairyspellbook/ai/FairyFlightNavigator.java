package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 服务端飞行目标持有的短期路线。所有世界查询都在服务器线程进行。 */
final class FairyFlightNavigator {
   private final TamableFairyEntity fairy;
   private FlightPathfinder search;
   private List<Vec3> path = List.of();
   private int index;
   private Vec3 plannedFor;
   private int retryAt;
   private int refreshAt;
   private Vec3 previous;
   private int stalled;
   private Vec3 detourOwner;
   private int detourDeadline;
   private boolean viaEdge;
   private boolean doorAhead;

   FairyFlightNavigator(TamableFairyEntity fairy) {
      this.fairy = fairy;
   }

   void reset() {
      detourOwner = null;
      clearPath();
   }

   boolean roundingEdge() {
      return viaEdge && index < path.size() - 1;
   }

   private void clearPath() {
      viaEdge = false;
      search = null;
      path = List.of();
      index = 0;
      plannedFor = null;
      retryAt = 0;
      previous = null;
      stalled = 0;
   }

   /** 低顶房间中，主人的脚上方 0.6 格不一定能放下整只妖精。 */
   Vec3 anchor(LivingEntity entity, double height) {
      Vec3 point = entity.position().add(0, height, 0);
      if (fits(point)) return point;
      Vec3 low = entity.position().add(0, 0.25, 0);
      return fits(low) ? low : entity.position();
   }

   boolean fits(Vec3 point) {
      return clear(point, point);
   }

   boolean direct(Vec3 point) {
      return clear(fairy.position(), point);
   }

   /**
    * 对整条线段分段扫过真实的碰撞箱。轴向边一次就能检查，斜线分段以免把远处拐角也包进来。
    * 不以方块是否为空气判定，栅栏、楼梯、活板门和模组方块均走游戏的碰撞形状。
    */
   boolean clear(Vec3 from, Vec3 to) {
      return clear(from, to, false);
   }

   private boolean route(Vec3 from, Vec3 to) {
      return clear(from, to, true);
   }

   private boolean clear(Vec3 from, Vec3 to, boolean allowDoors) {
      Vec3 delta = to.subtract(from);
      int axes = (delta.x == 0 ? 0 : 1) + (delta.y == 0 ? 0 : 1) + (delta.z == 0 ? 0 : 1);
      double longest = Math.max(Math.abs(delta.y), Math.max(Math.abs(delta.x), Math.abs(delta.z)));
      int count = Math.max(1, Mth.ceil(longest / (axes <= 1 ? 6.0 : 0.5)));
      Vec3 step = delta.scale(1.0 / count);
      AABB sweep = fairy.getBoundingBox().move(from.subtract(fairy.position())).expandTowards(step);
      for (int i = 0; i < count; i++) {
         if (!insideWorld(sweep) || !(allowDoors ? FairyDoorPassage.passable(fairy, sweep) : fairy.level().noCollision(fairy, sweep))) return false;
         sweep = sweep.move(step);
      }
      return true;
   }

   private boolean free(AABB box) {
      return insideWorld(box) && fairy.level().noCollision(fairy, box);
   }

   private boolean insideWorld(AABB box) {
      Level level = fairy.level();
      return box.minY >= level.getMinBuildHeight() && box.maxY <= level.getMaxBuildHeight()
         && level.getWorldBorder().isWithinBounds(box)
         && level.hasChunksAt(Mth.floor(box.minX), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxZ));
   }

   // 关门、活塞等可能使起点已与方块相交。只沿单轴向最近的空位挤出，
   // 步长不超过碰撞箱宽度，实际移动仍交给游戏处理，不改坐标或关闭碰撞。
   private Vec3 escapeOverlap(double speed) {
      reset();
      double limit = Math.min(0.6, fairy.getBbWidth());
      for (double distance = 0.1; distance <= limit + 1.0E-6; distance += 0.1) {
         for (Direction direction : Direction.values()) {
            Vec3 axis = Vec3.atLowerCornerOf(direction.getNormal());
            if (free(fairy.getBoundingBox().move(axis.scale(distance)))) {
               return axis.scale(Math.min(speed, distance));
            }
         }
      }
      return Vec3.ZERO;
   }

   Vec3 velocity(Vec3 destination, double speed) {
      doorAhead = false;
      Vec3 here = fairy.position();
      AABB body = fairy.getBoundingBox();
      // 身处门洞时若门被关上，可在实际移动前重新打开，窄竖井中不必强行横移。
      if (!insideWorld(body) || !FairyDoorPassage.passable(fairy, body)) return escapeOverlap(speed);
      if (previous != null && here.distanceToSqr(previous) < 1.0E-6) {
         if (++stalled >= 12) reset();
      } else {
         stalled = 0;
         // 已验证可绕行且仍在移动，才暂缓自动召回。主人远离或妖精停滞后恢复原规则。
         if (detourOwner != null && previous != null && fairy.tickCount < detourDeadline
            && fairy.getOwner() instanceof Player owner && owner.position().distanceToSqr(detourOwner) <= 144) {
            fairy.deferRecallForDetour();
         }
      }
      previous = null;
      Vec3 point = waypoint(here, destination);
      Vec3 delta = point.subtract(here);
      double length = delta.length();
      if (length < 1.0E-5 || speed <= 0) return Vec3.ZERO;
      Vec3 step = delta.scale(Math.min(speed, length) / length);
      // 原版实体按轴依次移动。高速冲刺即使斜线畅通，单刻扫过的整个盒子也必须能通过。
      AABB sweep = fairy.getBoundingBox().expandTowards(step);
      while (!free(sweep)) {
         if (insideWorld(sweep) && FairyDoorPassage.passable(fairy, sweep)) {
            doorAhead = true;
            break;
         }
         if (step.lengthSqr() < 1.0E-5) {
            reset();
            return Vec3.ZERO;
         }
         step = step.scale(0.5);
         sweep = fairy.getBoundingBox().expandTowards(step);
      }
      return step;
   }

   private Vec3 waypoint(Vec3 here, Vec3 destination) {
      int now = fairy.tickCount;
      // 门打开、墙拆除或目标重新进入直达范围时，立即结束绕行。
      if (route(here, destination)) {
         clearPath();
         return destination;
      }
      if (plannedFor != null && now >= refreshAt) {
         // 目标在平台另一侧跑动时，探测要有时间扫到外圈。选好边缘后沿已验证的两段换层，
         // 再按目标的实时位置靠近；换楼层或拐点超出追击范围时才放弃这条绕行路线。
         boolean sameLayer = Math.abs(destination.y - plannedFor.y) <= 1.5;
         boolean keepEdge = roundingEdge() && sameLayer && path.get(index).distanceToSqr(destination) <= 46 * 46;
         double movementLimit = search == null ? 4 : sameLayer && search.probingEdge() ? 144 : 36;
         if (!keepEdge && plannedFor.distanceToSqr(destination) > movementLimit) reset();
      }
      if (now < retryAt) return here;

      while (index < path.size() && here.distanceToSqr(path.get(index)) < 1.0E-6) index++;
      if (index < path.size() && !route(here, path.get(index))) reset();
      if (index >= path.size()) {
         if (search == null) {
            plannedFor = destination;
            refreshAt = now + 10;
            search = new FlightPathfinder(here, destination);
         }
         List<Vec3> result = search.advance(this::route);
         if (result == null) return here;
         viaEdge = search.viaEdge();
         if (viaEdge && fairy.getOwner() != null) {
            detourOwner = fairy.getOwner().position();
            detourDeadline = now + 800;
         }
         search = null;
         path = result;
         index = 0;
         if (path.isEmpty()) {
            retryAt = now + 16 + (fairy.getId() & 7);
            return here;
         }
         if (!route(here, path.get(0))) {
            reset();
            return here;
         }
      }

      // 在可通行范围内跳过格点，保留真正需要转弯的路标。
      for (int next = Math.min(path.size() - 1, index + 6); !viaEdge && next > index; next--) {
         if (route(here, path.get(next))) {
            index = next;
            break;
         }
      }
      return path.get(index);
   }

   /** 每刻只让一个控制器写入移动速度，避免原版飞行导航把妖精再推回墙上。 */
   void move(Vec3 velocity) {
      // 跟随时先转身再移动，只有真正写入本刻速度时才打开门。
      if (doorAhead && velocity.lengthSqr() > 0.0
         && !fairy.doorPassage().openForStep(fairy, fairy.getBoundingBox().expandTowards(velocity))) {
         reset();
         velocity = Vec3.ZERO;
      }
      doorAhead = false;
      if (fairy.getNavigation().isInProgress()) fairy.getNavigation().stop();
      fairy.getMoveControl().setWantedPosition(fairy.getX(), fairy.getY(), fairy.getZ(), 0);
      fairy.setSpeed(0);
      fairy.setZza(0);
      fairy.setYya(0);
      fairy.setXxa(0);
      fairy.setDeltaMovement(velocity);
      previous = velocity.lengthSqr() > 1.0E-6 ? fairy.position() : null;
   }
}
