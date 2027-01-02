package cn.blockforge.generated.fairyspellbook.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.world.phys.Vec3;

/**
 * 分帧加权 A*。格点是方块水平中心，脚高每半格一层，支持半砖和低矮通道。
 * 搜索只走六条轴向边，避免斜穿方块的棱角。实际飞行时再按碰撞箱拉直折线。
 */
final class FlightPathfinder {
   private static final int PER_TICK = 80;
   private static final int MAX_NODES = 2048;
   // 在密集局部搜索之外逐刻探测大平台边缘，避免将半径 30 格的整个空间都展开。
   private static final int EDGE_START = 160;
   private static final int EDGE_STEP = 4;
   private static final int EDGE_LIMIT = 44;
   private static final int EDGE_PROBES_PER_TICK = 4;
   private static final Vec3[] EDGE_DIRECTIONS = {
      new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1),
      new Vec3(1, 0, 1).normalize(), new Vec3(-1, 0, 1).normalize(),
      new Vec3(1, 0, -1).normalize(), new Vec3(-1, 0, -1).normalize()
   };
   private static final Vec3[] STEPS = {
      new Vec3(1, 0, 0), new Vec3(-1, 0, 0), new Vec3(0, 0, 1), new Vec3(0, 0, -1),
      new Vec3(0, 0.5, 0), new Vec3(0, -0.5, 0)
   };

   private record Node(Vec3 point, double cost, double remaining, @Nullable Node parent) {
      double score() {
         return cost + 1.2 * remaining;
      }
   }

   private final Vec3 start;
   private final Vec3 destination;
   private final PriorityQueue<Node> open = new PriorityQueue<>(
      Comparator.comparingDouble(Node::score).thenComparingDouble(Node::remaining));
   private final Map<Vec3, Node> best = new HashMap<>();
   private Node closest;
   private int expanded;
   private int edgeProbe;
   private boolean viaEdge;

   FlightPathfinder(Vec3 start, Vec3 destination) {
      this.start = start;
      this.destination = destination;
      this.closest = new Node(start, 0, estimate(start), null);
   }

   /** null 表示下刻接着找。到达搜索上限只返回能缩短距离的路线，绝不补一段穿墙直线。 */
   @Nullable
   List<Vec3> advance(BiPredicate<Vec3, Vec3> canFly) {
      if (expanded == 0) {
         if (canFly.test(start, destination)) return List.of(destination);
         // 妖精未必位于格点，墙边或台阶上的最近格点也可能不可达。
         double x = Math.floor(start.x) + 0.5;
         double y = Math.round(start.y * 2) * 0.5;
         double z = Math.floor(start.z) + 0.5;
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int dy = -1; dy <= 1; dy++) {
                  Vec3 point = new Vec3(x + dx, y + dy * 0.5, z + dz);
                  visit(closest, point, start.distanceTo(point), canFly);
               }
            }
         }
      }

      int budget = PER_TICK;
      if (probingEdge()) {
         List<Vec3> edgePath = probeEdge(canFly);
         if (edgePath != null) {
            viaEdge = true;
            return edgePath;
         }
         budget /= 2;
      }
      for (int i = 0; i < budget && expanded < MAX_NODES && !open.isEmpty(); i++) {
         Node node = open.remove();
         if (best.get(node.point) != node) continue;
         expanded++;
         if (node.point.distanceToSqr(destination) < closest.point.distanceToSqr(destination)) closest = node;
         if (node.point.distanceToSqr(destination) <= 4 && canFly.test(node.point, destination)) {
            return path(new Node(destination, 0, 0, node));
         }
         for (Vec3 step : STEPS) {
            visit(node, node.point.add(step), step.y == 0 ? 1 : 0.5, canFly);
         }
      }
      if (expanded < MAX_NODES && !open.isEmpty()) return null;
      if (closest.point.distanceTo(destination) + 0.25 >= start.distanceTo(destination)) return List.of();
      return path(closest);
   }

   boolean probingEdge() {
      return expanded >= EDGE_START && Math.abs(destination.y - start.y) >= 2.0
         && edgeProbe < EDGE_DIRECTIONS.length * (EDGE_LIMIT / EDGE_STEP);
   }

   boolean viaEdge() {
      return viaEdge;
   }

   /** 依次验证飞向边缘、沿边换层、飞回目标这三段。只接受从起点到终点都畅通的路线。 */
   @Nullable
   private List<Vec3> probeEdge(BiPredicate<Vec3, Vec3> canFly) {
      for (int i = 0; i < EDGE_PROBES_PER_TICK; i++) {
         int radius = (edgeProbe / EDGE_DIRECTIONS.length + 1) * EDGE_STEP;
         if (radius > EDGE_LIMIT) break;
         Vec3 offset = EDGE_DIRECTIONS[edgeProbe++ % EDGE_DIRECTIONS.length].scale(radius);
         Vec3 near = start.add(offset);
         Vec3 far = new Vec3(near.x, destination.y, near.z);
         // 避免绕到战斗目标的追击范围之外。远端稍留余量，容纳目标脚底与飞行高度差。
         if (near.distanceToSqr(destination) > 46 * 46) continue;
         if (canFly.test(near, far) && canFly.test(start, near) && canFly.test(far, destination)) {
            return List.of(near, far, destination);
         }
      }
      return null;
   }

   private void visit(Node from, Vec3 point, double length, BiPredicate<Vec3, Vec3> canFly) {
      double cost = from.cost + length;
      Node old = best.get(point);
      if (old != null && old.cost <= cost + 1.0E-6) return;
      if (!canFly.test(from.point, point)) return;
      Node node = new Node(point, cost, estimate(point), from);
      best.put(point, node);
      open.add(node);
   }

   private double estimate(Vec3 point) {
      return Math.abs(destination.x - point.x) + Math.abs(destination.y - point.y) + Math.abs(destination.z - point.z);
   }

   private List<Vec3> path(Node node) {
      List<Vec3> points = new ArrayList<>();
      for (; node.parent != null; node = node.parent) {
         if (!node.point.equals(node.parent.point)) points.add(node.point);
      }
      Collections.reverse(points);
      return points;
   }
}
