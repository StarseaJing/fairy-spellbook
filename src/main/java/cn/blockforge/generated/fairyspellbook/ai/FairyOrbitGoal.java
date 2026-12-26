package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.phys.AABB;

public class FairyOrbitGoal extends Goal {
   private static final double ENGAGE_RADIUS = 20.0;
   private static final double LEASH_RADIUS = 32.0;
   private static final double NATIVE_ATTACK_RANGE = 6.0;
   private static final double BASE_FLIGHT_SPEED = 0.16;
   private static final double DASH_STOP_DISTANCE = 3.0;
   private static final int RANGED_ATTACK_TICKS = 20;
   private static final double ORBIT_BOB = 0.4;
   private static final long COLLISION_FLIP_GUARD = 5L;
   private final TamableFairyEntity fairy;
   private int inRangeTicks;
   private int orbitDirection = 1;
   private long orbitFlipAt;
   private long lastFlipAt;

   public FairyOrbitGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.TARGET, Flag.LOOK));
   }

   public boolean canUse() {
      if (this.fairy.isSinging()) {
         return false;
      }

      LivingEntity target = this.resolveTarget();
      return target != null && (double)this.fairy.distanceTo(target) <= 20.0;
   }

   public boolean canContinueToUse() {
      if (this.fairy.isSinging()) {
         return false;
      }

      LivingEntity target = this.resolveTarget();
      return target != null && (double)this.fairy.distanceTo(target) <= 32.0;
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
         if (this.fairy instanceof CirnoEntity cirno && cirno.isChantingPerfectFreeze()) {
            this.stopMoving();
            return;
         }
         double distance = (double)this.fairy.distanceTo(target);
         this.tryNativeAttack(target, distance);
         if (state.getStance(now) == 1) {
            this.flyToward(target, dashSpeed());
         } else if (state.getStance(now) == 2) {
            if (this.flyAway(target, dashSpeed())) {
               state.setStance(0, 0L);
            }
         } else {
            this.keepDistance(target, orbitSpeed());
         }
      }
   }

   private static double orbitSpeed() {
      return 0.16 * Math.max(0.1, (Double)FairyConfig.ORBIT_SPEED_MULTIPLIER.get());
   }

   private static double dashSpeed() {
      return 0.16 * Math.max(0.1, (Double)FairyConfig.MELEE_DASH_SPEED_MULTIPLIER.get());
   }

   private void tryNativeAttack(LivingEntity target, double distance) {
      if (!this.fairy.getFairyState().isBarrageAttackEnabled() || !this.fairy.canUseBarrageAttack()) {
         this.inRangeTicks = 0;
         return;
      }

      double attackRange = Math.max(6.0, (Double)FairyConfig.COMBAT_DISTANCE.get() + 1.0);
      if (!(distance > attackRange) && this.fairy.hasLineOfSight(target)) {
         this.inRangeTicks++;
         if (this.inRangeTicks > 20) {
            this.inRangeTicks = 0;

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

   private void keepDistance(LivingEntity target, double speed) {
      long now = this.fairy.level().getGameTime();
      if (now >= this.orbitFlipAt) {
         this.flipOrbitDirection(now);
      }

      if (this.fairy.horizontalCollision && now - this.lastFlipAt >= 5L) {
         this.orbitDirection = -this.orbitDirection;
         this.lastFlipAt = now;
      }

      double desired = Math.max(1.0, (Double)FairyConfig.COMBAT_DISTANCE.get());
      double dx = this.fairy.getX() - target.getX();
      double dz = this.fairy.getZ() - target.getZ();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      double currentAngle = horizontal < 0.001 ? this.fairy.getRandom().nextDouble() * Math.PI * 2.0 : Math.atan2(dz, dx);
      double perTick = Math.min(2.5, speed * this.flyingSpeed());
      double stepAngle = Math.min(0.9, perTick / Math.max(1.0, desired));
      double aimAngle;
      if (!(horizontal < desired * 0.7) && !(horizontal > desired * 1.8)) {
         aimAngle = currentAngle + (double)this.orbitDirection * stepAngle;
      } else {
         aimAngle = currentAngle;
      }

      double y = target.getY() + 1.0 + Math.sin((double)now * 0.15) * 0.4;
      double x = target.getX() + Math.cos(aimAngle) * desired;
      double z = target.getZ() + Math.sin(aimAngle) * desired;
      if (!this.canGoTo(x, y, z)) {
         if (now - this.lastFlipAt >= 5L) {
            this.orbitDirection = -this.orbitDirection;
            this.lastFlipAt = now;
         }

         aimAngle = currentAngle + (double)this.orbitDirection * stepAngle;
         x = target.getX() + Math.cos(aimAngle) * desired;
         z = target.getZ() + Math.sin(aimAngle) * desired;
         if (!this.canGoTo(x, y, z)) {
            if (!this.canGoTo(x, y + 1.5, z)) {
               this.stopMoving();
               return;
            }

            y++;
         }
      }

      this.steerWithObstacleFallback(x, y, z, speed, target);
   }

   private boolean flyAway(LivingEntity target, double speed) {
      double desired = Math.max(1.0, (Double)FairyConfig.COMBAT_DISTANCE.get());
      double dx = this.fairy.getX() - target.getX();
      double dz = this.fairy.getZ() - target.getZ();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (horizontal >= desired) {
         this.stopMoving();
         return true;
      } else {
         if (horizontal < 0.001) {
            dx = this.fairy.getRandom().nextDouble() * 2.0 - 1.0;
            dz = this.fairy.getRandom().nextDouble() * 2.0 - 1.0;
            horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal < 0.001) {
               this.stopMoving();
               return true;
            }
         }

         double x = target.getX() + dx / horizontal * desired;
         double z = target.getZ() + dz / horizontal * desired;
         double y = this.fairy.getY();
         if (this.canGoTo(x, y, z)) {
            this.steerWithObstacleFallback(x, y, z, speed, null);
         } else if (this.canGoTo(x, y + 1.5, z)) {
            this.steerWithObstacleFallback(x, y + 1.5, z, speed, null);
         } else {
            this.steerWithObstacleFallback(this.fairy.getX() + dx / horizontal * 2.0, y + 0.8, this.fairy.getZ() + dz / horizontal * 2.0, speed, null);
         }

         return false;
      }
   }

   private void flyToward(LivingEntity target, double speed) {
      if ((double)this.fairy.distanceTo(target) <= 3.0) {
         this.stopMoving();
      } else {
         double dx = this.fairy.getX() - target.getX();
         double dz = this.fairy.getZ() - target.getZ();
         double horizontal = Math.sqrt(dx * dx + dz * dz);
         double offsetScale = horizontal > 0.001 ? Math.min(1.5, horizontal * 0.5) / horizontal : 0.0;
         double aimX = target.getX() + dx * offsetScale;
         double aimZ = target.getZ() + dz * offsetScale;
         double aimY = target.getY() + Math.min(1.5, (double)target.getBbHeight() * 0.5);
         if (this.canGoTo(aimX, aimY, aimZ)) {
            this.steerWithObstacleFallback(aimX, aimY, aimZ, speed, target);
         } else if (this.canGoTo(aimX, aimY + 1.2, aimZ)) {
            this.steerWithObstacleFallback(aimX, aimY + 1.2, aimZ, speed, target);
         } else {
            this.fairy.getNavigation().moveTo(target, 1.5);
         }
      }
   }

   private void steerWithObstacleFallback(double x, double y, double z, double speed, LivingEntity navFallbackTarget) {
      double dx = x - this.fairy.getX();
      double dy = y - this.fairy.getY();
      double dz = z - this.fairy.getZ();
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (distance < 0.001) {
         this.stopMoving();
      } else {
         double perTick = Math.min(2.5, speed * this.flyingSpeed());
         double probeStep = Math.min(Math.max(perTick, 0.6), distance);
         double probeX = this.fairy.getX() + dx / distance * probeStep;
         double probeY = this.fairy.getY() + dy / distance * probeStep;
         double probeZ = this.fairy.getZ() + dz / distance * probeStep;
         if (this.canGoTo(probeX, probeY, probeZ)) {
            this.steerTo(x, y, z, speed);
         } else if (this.canGoTo(probeX, probeY + 1.2, probeZ)) {
            this.steerTo(x, y + 1.2, z, speed);
         } else {
            if (navFallbackTarget != null) {
               if ((this.fairy.tickCount + this.fairy.getId()) % 6 == 0 || !this.fairy.getNavigation().isInProgress()) {
                  this.fairy.getNavigation().moveTo(navFallbackTarget, 1.5);
               }
            } else {
               this.stopMoving();
            }
         }
      }
   }

   private void steerTo(double x, double y, double z, double speed) {
      double dx = x - this.fairy.getX();
      double dy = y - this.fairy.getY();
      double dz = z - this.fairy.getZ();
      double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
      if (distance < 0.001) {
         this.stopMoving();
      } else {
         this.idleMoveControl();
         double perTick = Math.min(2.5, speed * this.flyingSpeed());
         double step = Math.min(perTick, distance);
         this.fairy.setDeltaMovement(dx / distance * step, dy / distance * step, dz / distance * step);
      }
   }

   private void stopMoving() {
      this.idleMoveControl();
      this.fairy.setDeltaMovement(0.0, 0.0, 0.0);
   }

   private void idleMoveControl() {
      if (this.fairy.getNavigation().isInProgress()) {
         this.fairy.getNavigation().stop();
      }

      this.fairy.getMoveControl().setWantedPosition(this.fairy.getX(), this.fairy.getY(), this.fairy.getZ(), 0.0);
      this.fairy.setSpeed(0.0F);
      this.fairy.setZza(0.0F);
      this.fairy.setYya(0.0F);
      this.fairy.setXxa(0.0F);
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

   private boolean canGoTo(double x, double y, double z) {
      AABB box = this.fairy.getBoundingBox().move(x - this.fairy.getX(), y - this.fairy.getY(), z - this.fairy.getZ());
      return this.fairy.level().noCollision(this.fairy, box);
   }

   private void setHovering(boolean hovering) {
      if (this.fairy.isNoGravity() != hovering) {
         this.fairy.setNoGravity(hovering);
      }
   }

   private LivingEntity resolveTarget() {
      if (!this.fairy.isFairySitting() && !FairySuppressionZone.suppresses(this.fairy)) {
         LivingEntity target = this.fairy.getTarget();
         if (target == null || !FairyHelper.isAttackableTarget(target) || target == this.fairy) {
            return null;
         } else {
            return FairyHelper.isAlly(this.fairy, target) ? null : target;
         }
      } else {
         return null;
      }
   }
}
