package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.event.FairyBehaviour;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class FairyOrbitGoal extends Goal {
   private static final double NATIVE_ATTACK_RANGE = 6.0;
   private static final double BASE_FLIGHT_SPEED = 0.16;
   private static final double DASH_STOP_DISTANCE = 3.0;
   private static final int RANGED_ATTACK_TICKS = 20;
   private static final double ORBIT_BOB = 0.4;
   private static final long COLLISION_FLIP_GUARD = 5L;
   private static final int[] RING_OFFSETS = {0, 1, -1, 2, -2};
   private static final int[] APPROACH_OFFSETS = {0, 1, -1, 2, -2, 3, -3, 4};
   private final TamableFairyEntity fairy;
   private final FairyFlightNavigator flight;
   private Vec3 retreatPoint;
   private int lastTarget = -1;
   private int lastStance = -1;
   private int inRangeTicks;
   private int nextBarrageAt;
   private int orbitDirection = 1;
   private long orbitFlipAt;
   private long lastFlipAt;

   public FairyOrbitGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.flight = new FairyFlightNavigator(fairy);
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.TARGET, Flag.LOOK));
   }

   @Override
   public boolean requiresUpdateEveryTick() {
      return true;
   }

   public boolean canUse() {
      return this.resolveTarget() != null;
   }

   public boolean canContinueToUse() {
      return this.canUse();
   }

   public void start() {
      this.inRangeTicks = 0;
      this.orbitDirection = this.fairy.getRandom().nextBoolean() ? 1 : -1;
      this.lastFlipAt = this.fairy.level().getGameTime();
      this.orbitFlipAt = this.lastFlipAt + (long)flipTicks();
      this.fairy.getNavigation().stop();
      this.setHovering(true);
   }

   public void stop() {
      this.inRangeTicks = 0;
      this.retreatPoint = null;
      this.stopMoving();
   }

   public void tick() {
      LivingEntity target = this.resolveTarget();
      if (target != null) {
         FairyState state = this.fairy.getFairyState();
         this.setHovering(true);
         long now = this.fairy.level().getGameTime();
         this.faceTarget(target);
         this.fairy.getLookControl().setLookAt(target, 30.0F, 30.0F);
         double distance = (double)this.fairy.distanceTo(target);
         // 旧目标每两刻运行一次，避障需要逐刻更新，弹幕仍保持原来的节奏。
         if (((fairy.tickCount + fairy.getId()) & 1) == 0
            && !(fairy instanceof CirnoEntity cirno && cirno.isChantingPerfectFreeze())) {
            this.tryNativeAttack(target, distance);
         }
         int stance = state.getStance(now);
         if (target.getId() != lastTarget || stance != lastStance) {
            if (target.getId() != lastTarget || stance == FairyState.STANCE_RETREAT
               || lastStance == FairyState.STANCE_RETREAT || !flight.roundingEdge()) flight.reset();
            retreatPoint = null;
            lastTarget = target.getId();
            lastStance = stance;
         }
         if (stance == FairyState.STANCE_RETREAT) {
            if (flyAway(target, dashSpeed())) state.setStance(FairyState.STANCE_ORBIT, 0L);
         } else if (stance == FairyState.STANCE_DASH) {
            if (distance <= DASH_STOP_DISTANCE && !fairy.doorPassage().crossing(fairy) && fairy.hasLineOfSight(target)) stopMoving();
            else approach(target, dashSpeed());
         } else if (flight.roundingEdge() || fairy.doorPassage().crossing(fairy) || !fairy.hasLineOfSight(target)) {
            // 隔墙时环绕点可能就在墙的这一面。先绕向敌人，重新看见后才恢复环绕。
            approach(target, orbitSpeed());
         } else {
            keepDistance(target, orbitSpeed());
         }
      } else {
         stopMoving();
      }
   }

   private static double orbitSpeed() {
      return BASE_FLIGHT_SPEED * Math.max(0.1, (Double)FairyConfig.ORBIT_SPEED_MULTIPLIER.get());
   }

   private static double dashSpeed() {
      return BASE_FLIGHT_SPEED * Math.max(0.1, (Double)FairyConfig.MELEE_DASH_SPEED_MULTIPLIER.get());
   }

   private void tryNativeAttack(LivingEntity target, double distance) {
      if (!this.fairy.getFairyState().isBarrageAttackEnabled() || !this.fairy.canUseBarrageAttack()) {
         this.inRangeTicks = 0;
         return;
      }

      double attackRange = Math.max(NATIVE_ATTACK_RANGE, (Double)FairyConfig.COMBAT_DISTANCE.get() + 1.0);
      if (!(distance > attackRange) && this.fairy.hasLineOfSight(target)) {
         this.inRangeTicks++;
         // 护主或自卫时在射程内可立刻打出首发。换目标也不能绕过原有的弹幕间隔。
         if (fairy.tickCount >= nextBarrageAt
            && (inRangeTicks > RANGED_ATTACK_TICKS || FairyBehaviour.canPreemptThreat(fairy, target))) {
            inRangeTicks = 0;
            nextBarrageAt = fairy.tickCount + 2 * (RANGED_ATTACK_TICKS + 1);

            try {
               this.fairy.performRangedAttack(target, Math.max(0.0F, 1.0F - (float)(distance / attackRange)));
            } catch (Exception var7) {
               FairySpellbook.LOGGER.debug("Native fairy danmaku attack failed for {}", this.fairy.getUUID(), var7);
            }
         }
      } else {
         this.inRangeTicks = 0;
      }
   }

   private static int flipTicks() {
      return Math.max(10, (Integer)FairyConfig.ORBIT_DIRECTION_FLIP_TICKS.get());
   }

   private void flipOrbitDirection(long now) {
      this.orbitDirection = -this.orbitDirection;
      this.orbitFlipAt = now + (long)flipTicks();
      this.lastFlipAt = now;
   }

   private void approach(LivingEntity target, double speed) {
      double height = Math.min(1.0, target.getBbHeight() * 0.5);
      Vec3 destination = flight.anchor(target, height);
      if (destination.equals(target.position()) && !flight.fits(destination)) {
         // 实体碰撞可能让目标中心不可达。在包围盒外选能容纳妖精且看得见目标的近战位置。
         Vec3 offset = fairy.position().subtract(target.position());
         double angle = Math.atan2(offset.z, offset.x);
         double radius = Math.sqrt(2.0) * (target.getBbWidth() + fairy.getBbWidth()) * 0.5 + 0.15;
         destination = findRingPoint(target, radius, angle, target.getY() + height, true, APPROACH_OFFSETS);
         if (destination == null) {
            stopMoving();
            return;
         }
      }
      steer(destination, speed);
   }

   private void keepDistance(LivingEntity target, double speed) {
      long now = fairy.level().getGameTime();
      if (now >= orbitFlipAt) flipOrbitDirection(now);
      double radius = Math.max(1.0, FairyConfig.COMBAT_DISTANCE.get());
      Vec3 offset = fairy.position().subtract(target.position());
      double horizontal = offset.horizontalDistance();
      double angle = Math.atan2(offset.z, offset.x);
      double turn = horizontal >= radius * 0.7 && horizontal <= radius * 1.8
         ? Math.min(0.9, speed * flyingSpeed() / radius) : 0;
      double y = target.getY() + 1.0 + Math.sin(now * 0.15) * ORBIT_BOB;
      Vec3 preferred = ring(target, radius, angle + orbitDirection * turn, y);
      if (flight.direct(preferred) && visibleFrom(preferred, target)) {
         steer(preferred, speed);
         return;
      }
      if (turn > 0 && now - lastFlipAt >= COLLISION_FLIP_GUARD) {
         Vec3 opposite = ring(target, radius, angle - orbitDirection * turn, y);
         if (flight.direct(opposite) && visibleFrom(opposite, target)) {
            flipOrbitDirection(now);
            steer(opposite, speed);
            return;
         }
      }
      Vec3 alternative = findRingPoint(target, radius, angle + orbitDirection * turn, y, true);
      if (alternative != null) steer(alternative, speed);
      else if (fairy.distanceTo(target) > radius + 1) approach(target, speed);
      else stopMoving();
   }

   private boolean flyAway(LivingEntity target, double speed) {
      double radius = Math.max(1.0, FairyConfig.COMBAT_DISTANCE.get());
      Vec3 offset = fairy.position().subtract(target.position());
      if (offset.horizontalDistance() >= radius - 0.05) {
         stopMoving();
         return true;
      }
      // 侧飞会改变朝外的径向角。先飞完已选的这一段，避免每刻重选而在角落反复折返。
      if (retreatPoint != null && fairy.position().distanceToSqr(retreatPoint) > 0.01
         && retreatPoint.subtract(target.position()).horizontalDistance() > offset.horizontalDistance()
         && flight.direct(retreatPoint)) {
         steer(retreatPoint, speed);
         return false;
      }
      double angle = Math.atan2(offset.z, offset.x);
      Vec3 escape = findRingPoint(target, radius, angle, fairy.getY(), false);
      // 有限的后撤时间里，能立刻拉开距离的侧面空位优先于墙后的远点。
      double nearer = offset.horizontalDistance() + 2;
      if (nearer < radius && (escape == null || !flight.direct(escape))) {
         Vec3 nearby = findRingPoint(target, nearer, angle, fairy.getY(), false);
         if (nearby != null && flight.direct(nearby)) escape = nearby;
      }
      retreatPoint = escape;
      if (escape == null) stopMoving();
      else steer(escape, speed);
      return escape == null;
   }

   private Vec3 ring(LivingEntity target, double radius, double angle, double y) {
      return new Vec3(target.getX() + Math.cos(angle) * radius, y, target.getZ() + Math.sin(angle) * radius);
   }

   private boolean visibleFrom(Vec3 point, LivingEntity target) {
      return fairy.level().clip(new ClipContext(point.add(0, fairy.getEyeHeight(), 0), target.getEyePosition(),
         ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, fairy)).getType() == HitResult.Type.MISS;
   }

   private Vec3 findRingPoint(LivingEntity target, double radius, double angle, double y, boolean needSight) {
      return findRingPoint(target, radius, angle, y, needSight, RING_OFFSETS);
   }

   private Vec3 findRingPoint(LivingEntity target, double radius, double angle, double y, boolean needSight, int[] offsets) {
      // 先在期望方向试上、下方，再向两侧换位。后撤时不跨过敌人。
      Vec3 detour = null;
      double[] heights = {y, target.getY(), y + 1.5, y - 1.5};
      for (int side : offsets) {
         double a = angle + side * orbitDirection * Math.PI / 4;
         for (double height : heights) {
            Vec3 point = ring(target, radius, a, height);
            if (!flight.fits(point) || needSight && !visibleFrom(point, target)) continue;
            if (flight.direct(point)) return point;
            if (detour == null) detour = point;
         }
      }
      return detour;
   }

   private void steer(Vec3 point, double speed) {
      flight.move(flight.velocity(point, Math.min(2.5, speed * flyingSpeed())));
   }

   private void stopMoving() {
      flight.reset();
      flight.move(Vec3.ZERO);
   }

   private double flyingSpeed() {
      try {
         double value = this.fairy.getAttributeValue(Attributes.FLYING_SPEED);
         if (value > 0.0) {
            return value;
         }

         double walking = this.fairy.getAttributeValue(Attributes.MOVEMENT_SPEED);
         if (walking > 0.0) {
            return walking;
         }
      } catch (Exception var5) {
         FairySpellbook.LOGGER.debug("Failed to read flying speed for {}", this.fairy.getUUID(), var5);
      }

      return 0.4;
   }

   private void faceTarget(LivingEntity target) {
      double dx = target.getX() - this.fairy.getX();
      double dz = target.getZ() - this.fairy.getZ();
      if (!(dx * dx + dz * dz < 1.0E-4)) {
         float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
         this.fairy.setYRot(yaw);
         this.fairy.setYHeadRot(yaw);
         this.fairy.setYBodyRot(yaw);
      }
   }

   private void setHovering(boolean hovering) {
      if (this.fairy.isNoGravity() != hovering) {
         this.fairy.setNoGravity(hovering);
      }
   }

   private LivingEntity resolveTarget() {
      if (this.fairy.isSinging() || this.fairy.isFairySitting() || FairySuppressionZone.suppresses(this.fairy)) {
         return null;
      }
      LivingEntity target = this.fairy.getTarget();
      return this.fairy.canEngage(target) ? target : null;
   }
}
