package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 跟随模式：离主人超过 followDistance 时朝主人飞；飞进这个距离后本目标就让位给
 * {@link FairyWanderGoal}，由它在主人身边以游荡模式的慢速随机飞行，直到再次超出
 * followDistance 再飞回主人身边。
 * 飞向主人时始终保持"先转身、对准之后再飞"，不会一边扭身一边横向平移。
 */
public class FairyFollowOwnerGoal extends Goal {
   private static final double FOLLOW_SPEED_BASE = 0.16;
   private static final int REPATH_INTERVAL = 10;
   private static final int TELEPORT_ATTEMPTS = 12;
   private static final double FOLLOW_HEIGHT = 0.6;
   private static final float TURN_STEP_YAW = 14.0F;
   private static final float TURN_STEP_PITCH = 9.0F;
   private static final float MOVE_ALIGN_YAW = 22.0F;
   private static final float MOVE_ALIGN_PITCH = 28.0F;
   private final TamableFairyEntity fairy;

   public FairyFollowOwnerGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public static double followDistance() {
      return Math.max(2.0, (Double)FairyConfig.FOLLOW_DISTANCE.get());
   }

   public boolean canUse() {
      if (!this.fairy.isTame() || this.fairy.isSinging() || this.fairy.getBehaviour() != 0 || this.fairy.isFairySitting() || this.fairy.getTarget() != null) {
         return false;
      }

      if (!(this.fairy.getOwner() instanceof Player owner)) {
         return true;
      } else {
         return !isOwnerAvailable(owner) || (double)this.fairy.distanceTo(owner) > followDistance();
      }
   }

   public boolean canContinueToUse() {
      if (!this.fairy.isTame() || this.fairy.isSinging() || this.fairy.getBehaviour() != 0 || this.fairy.isFairySitting() || this.fairy.getTarget() != null) {
         return false;
      }

      if (!(this.fairy.getOwner() instanceof Player owner)) {
         return true;
      } else {
         return !isOwnerAvailable(owner) || (double)this.fairy.distanceTo(owner) > followDistance() - 0.5;
      }
   }

   private boolean isOwnerAvailable(Player owner) {
      return owner.isAlive() && owner.level() == this.fairy.level();
   }

   public void start() {
      this.setHovering();
      this.fairy.getNavigation().stop();
   }

   public void stop() {
      this.fairy.getNavigation().stop();
   }

   public void tick() {
      this.setHovering();
      if (this.fairy.getOwner() instanceof Player owner && owner.isAlive() && owner.level() == this.fairy.level()) {
         double distance = (double)this.fairy.distanceTo(owner);
         if (distance > (Double)FairyConfig.TELEPORT_DISTANCE.get()) {
            trySafeTeleportToOwner(this.fairy, owner);
            return;
         }

         if (distance <= followDistance() - 0.5) {
            this.hoverInPlace();
            return;
         }

         this.flyTowardOwner(owner, this.followSpeed());
      } else {
         this.hoverInPlace();
      }
   }

   /** 朝主人飞：先把视线对准要飞的方向，对准之后才真正施加飞行速度。 */
   private void flyTowardOwner(Player owner, double speed) {
      double perTick = Math.min(2.5, speed * this.flyingSpeed());
      if (perTick < 0.01) {
         this.hoverInPlace();
         return;
      }

      double dx = owner.getX() - this.fairy.getX();
      double dz = owner.getZ() - this.fairy.getZ();
      double targetY = owner.getY() + FOLLOW_HEIGHT;
      double dy = targetY - this.fairy.getY();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (horizontal < 0.001 && Math.abs(dy) < 0.001) {
         this.hoverInPlace();
         return;
      }

      double moveX = horizontal > 0.001 ? dx / horizontal : 0.0;
      double moveZ = horizontal > 0.001 ? dz / horizontal : 0.0;
      double vertical = Mth.clamp(dy * 0.25, -0.8, 0.8);

      double velocityX = moveX * perTick;
      double velocityY = vertical * perTick;
      double velocityZ = moveZ * perTick;

      float wantYaw = horizontal > 0.001
         ? (float)(Math.toDegrees(Math.atan2(velocityZ, velocityX)) - 90.0)
         : this.fairy.getYRot();
      double horizontalSpeed = Math.sqrt(velocityX * velocityX + velocityZ * velocityZ);
      float wantPitch = (float)(-Math.toDegrees(Math.atan2(velocityY, Math.max(0.001, horizontalSpeed))));
      wantPitch = Mth.clamp(wantPitch, -35.0F, 35.0F);
      this.turnToward(wantYaw, wantPitch, TURN_STEP_YAW, TURN_STEP_PITCH);

      float yawError = Math.abs(Mth.wrapDegrees(wantYaw - this.fairy.getYRot()));
      float pitchError = Math.abs(wantPitch - this.fairy.getXRot());
      if (yawError <= MOVE_ALIGN_YAW && pitchError <= MOVE_ALIGN_PITCH) {
         this.steerVelocity(owner, velocityX, velocityY, velocityZ);
      } else {
         this.hoverInPlace();
      }
   }

   /** 真正施加飞行速度；被挡住时尝试抬升或改用寻路绕过去。 */
   private void steerVelocity(Player owner, double velocityX, double velocityY, double velocityZ) {
      double length = Math.sqrt(velocityX * velocityX + velocityY * velocityY + velocityZ * velocityZ);
      if (length < 0.001) {
         this.hoverInPlace();
         return;
      }

      double probeStep = Math.min(Math.max(length, 0.6), 2.5);
      double probeX = this.fairy.getX() + velocityX / length * probeStep;
      double probeY = this.fairy.getY() + velocityY / length * probeStep;
      double probeZ = this.fairy.getZ() + velocityZ / length * probeStep;
      if (this.canGoTo(probeX, probeY, probeZ)) {
         this.idleMoveControl();
         this.fairy.setDeltaMovement(velocityX, velocityY, velocityZ);
      } else if (this.canGoTo(probeX, probeY + 1.2, probeZ)) {
         this.idleMoveControl();
         this.fairy.setDeltaMovement(velocityX, Math.max(velocityY, 0.04), velocityZ);
      } else {
         if ((this.fairy.tickCount + this.fairy.getId()) % REPATH_INTERVAL == 0 || !this.fairy.getNavigation().isInProgress()) {
            double multiplier = Math.max(0.1, (Double)FairyConfig.FOLLOW_SPEED_MULTIPLIER.get())
               * this.fairy.getFollowFlightSpeedMultiplier();
            this.fairy.getNavigation().moveTo(owner, Math.max(1.0, 1.2 * multiplier));
         }

         Vec3 motion = this.fairy.getDeltaMovement();
         this.fairy.setDeltaMovement(motion.x * 0.4, motion.y * 0.4, motion.z * 0.4);
      }
   }

   private double followSpeed() {
      double multiplier = Math.max(0.1, (Double)FairyConfig.FOLLOW_SPEED_MULTIPLIER.get())
         * this.fairy.getFollowFlightSpeedMultiplier();
      return FOLLOW_SPEED_BASE * multiplier;
   }

   /** 原地转向/悬停：快速把残余速度收掉，保持位置不飘。 */
   private void hoverInPlace() {
      this.idleMoveControl();
      Vec3 motion = this.fairy.getDeltaMovement();
      double keep = 0.4;
      this.fairy.setDeltaMovement(motion.x * keep, motion.y * keep, motion.z * keep);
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
      } catch (Exception ignored) {
      }

      return 0.4;
   }

   private boolean canGoTo(double x, double y, double z) {
      AABB box = this.fairy.getBoundingBox().move(x - this.fairy.getX(), y - this.fairy.getY(), z - this.fairy.getZ());
      return this.fairy.level().noCollision(this.fairy, box);
   }

   private void turnToward(float targetYaw, float targetPitch, float maxYawStep, float maxPitchStep) {
      float yaw = this.fairy.getYRot();
      float nextYaw = yaw + Mth.clamp(Mth.wrapDegrees(targetYaw - yaw), -maxYawStep, maxYawStep);
      float headYaw = this.fairy.getYHeadRot();
      float nextHeadYaw = headYaw + Mth.clamp(Mth.wrapDegrees(targetYaw - headYaw), -maxYawStep * 1.6F, maxYawStep * 1.6F);
      float pitch = this.fairy.getXRot();
      float nextPitch = pitch + Mth.clamp(targetPitch - pitch, -maxPitchStep, maxPitchStep);
      this.fairy.setYRot(nextYaw);
      this.fairy.setYHeadRot(nextHeadYaw);
      this.fairy.yBodyRot = nextYaw;
      this.fairy.setXRot(nextPitch);
   }

   private void setHovering() {
      if (!this.fairy.isNoGravity()) {
         this.fairy.setNoGravity(true);
      }
   }

   public static boolean trySafeTeleportToOwner(TamableFairyEntity fairy, Player owner) {
      Level level = fairy.level();
      RandomSource random = level.getRandom();
      double baseX = owner.getX();
      double baseY = owner.getY();
      double baseZ = owner.getZ();

      for (int attempt = 0; attempt < TELEPORT_ATTEMPTS; attempt++) {
         double candidateX = baseX + (random.nextDouble() - 0.5) * 4.0;
         double candidateY = baseY + random.nextDouble() * 2.5 - 0.5;
         double candidateZ = baseZ + (random.nextDouble() - 0.5) * 4.0;
         if (isSafeTeleportSpot(fairy, level, candidateX, candidateY, candidateZ)) {
            executeTeleport(fairy, candidateX, candidateY, candidateZ);
            return true;
         }
      }

      if (isSafeTeleportSpot(fairy, level, baseX, baseY + 0.1, baseZ)) {
         executeTeleport(fairy, baseX, baseY + 0.1, baseZ);
         return true;
      }

      return false;
   }

   private static boolean isSafeTeleportSpot(TamableFairyEntity fairy, Level level, double x, double y, double z) {
      if (y <= (double)level.getMinBuildHeight() + 1.0 || y >= (double)level.getMaxBuildHeight() - 2.0) {
         return false;
      }

      AABB box = fairy.getBoundingBox().move(x - fairy.getX(), y - fairy.getY(), z - fairy.getZ());
      if (!level.noCollision(fairy, box)) {
         return false;
      }

      if (level.containsAnyLiquid(box)) {
         return false;
      }

      BlockPos feetPos = BlockPos.containing(x, y, z);
      if (isHazardousBlock(level.getBlockState(feetPos))
         || isHazardousBlock(level.getBlockState(feetPos.above()))
         || isHazardousBlock(level.getBlockState(feetPos.below()))) {
         return false;
      }

      return !level.collidesWithSuffocatingBlock(fairy, box.deflate(0.05));
   }

   private static boolean isHazardousBlock(BlockState state) {
      return state.is(Blocks.LAVA)
         || state.is(Blocks.FIRE)
         || state.is(Blocks.SOUL_FIRE)
         || state.is(Blocks.MAGMA_BLOCK)
         || state.is(Blocks.CACTUS)
         || state.is(Blocks.SWEET_BERRY_BUSH)
         || state.is(Blocks.WITHER_ROSE)
         || state.is(Blocks.POWDER_SNOW);
   }

   private static void executeTeleport(TamableFairyEntity fairy, double x, double y, double z) {
      if (fairy.level() instanceof ServerLevel serverLevel) {
         serverLevel.sendParticles(ParticleTypes.PORTAL, fairy.getX(), fairy.getY() + 0.5, fairy.getZ(), 16, 0.3, 0.5, 0.3, 0.1);
      }

      fairy.teleportTo(x, y, z);
      fairy.getNavigation().stop();
      fairy.setDeltaMovement(Vec3.ZERO);
      fairy.setNoGravity(true);
   }
}
