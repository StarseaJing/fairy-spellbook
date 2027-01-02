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
 * 距离合适且中间能直接飞通时，才把移动交回主人的近身游荡目标。
 * 飞向主人时始终保持"先转身、对准之后再飞"，不会一边扭身一边横向平移。
 */
public class FairyFollowOwnerGoal extends Goal {
   private static final double FOLLOW_SPEED_BASE = 0.16;
   private static final int TELEPORT_ATTEMPTS = 12;
   private static final double FOLLOW_HEIGHT = 0.6;
   private static final float TURN_STEP_YAW = 14.0F;
   private static final float TURN_STEP_PITCH = 9.0F;
   private static final float MOVE_ALIGN_YAW = 22.0F;
   private static final float MOVE_ALIGN_PITCH = 28.0F;
   private final TamableFairyEntity fairy;

   private final FairyFlightNavigator flight;

   public FairyFollowOwnerGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.flight = new FairyFlightNavigator(fairy);
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public static double followDistance() {
      return Math.max(2.0, (Double)FairyConfig.FOLLOW_DISTANCE.get());
   }

   @Override
   public boolean requiresUpdateEveryTick() {
      return true;
   }

   public boolean canUse() {
      return shouldFollow(followDistance());
   }

   public boolean canContinueToUse() {
      return shouldFollow(followDistance() - 0.5);
   }

   private boolean shouldFollow(double range) {
      if (!fairy.isTame() || fairy.isSinging() || fairy.getBehaviour() != 0 || fairy.isFairySitting() || fairy.getTarget() != null) {
         return false;
      }
      return !(fairy.getOwner() instanceof Player owner) || !isOwnerAvailable(owner)
         || fairy.distanceTo(owner) > range || fairy.doorPassage().crossing(fairy) || !flight.direct(flight.anchor(owner, FOLLOW_HEIGHT));
   }

   private boolean isOwnerAvailable(Player owner) {
      return owner.isAlive() && owner.level() == this.fairy.level();
   }

   public void start() {
      this.setHovering();
      this.fairy.getNavigation().stop();
   }

   public void stop() {
      flight.reset();
      flight.move(Vec3.ZERO);
   }

   public void tick() {
      this.setHovering();
      if (!(fairy.getOwner() instanceof Player owner) || !isOwnerAvailable(owner)) {
         stop();
         return;
      }
      double distance = fairy.distanceTo(owner);
      if (distance > FairyConfig.TELEPORT_DISTANCE.get() && trySafeTeleportToOwner(fairy, owner)) {
         flight.reset();
         return;
      }
      Vec3 destination = flight.anchor(owner, FOLLOW_HEIGHT);
      if (distance <= followDistance() - 0.5 && !fairy.doorPassage().crossing(fairy) && flight.direct(destination)) {
         stop();
         return;
      }
      Vec3 velocity = flight.velocity(destination, Math.min(2.5, followSpeed() * flyingSpeed()));
      double horizontal = velocity.horizontalDistance();
      if (velocity.lengthSqr() < 1.0E-10) {
         flight.move(Vec3.ZERO);
         return;
      }

      // 面向当前路标，而非始终面向墙后的主人。竖直升降时沿用当前朝向。
      float wantYaw = horizontal > 0.001
         ? (float)(Math.toDegrees(Math.atan2(velocity.z, velocity.x)) - 90.0) : fairy.getYRot();
      float wantPitch = Mth.clamp((float)-Math.toDegrees(Math.atan2(velocity.y, horizontal)), -35.0F, 35.0F);
      turnToward(wantYaw, wantPitch, TURN_STEP_YAW, TURN_STEP_PITCH);
      float yawError = Math.abs(Mth.wrapDegrees(wantYaw - fairy.getYRot()));
      float pitchError = Math.abs(wantPitch - fairy.getXRot());
      flight.move(yawError <= MOVE_ALIGN_YAW && pitchError <= MOVE_ALIGN_PITCH ? velocity : Vec3.ZERO);
   }

   private double followSpeed() {
      double multiplier = Math.max(0.1, (Double)FairyConfig.FOLLOW_SPEED_MULTIPLIER.get())
         * this.fairy.getFollowFlightSpeedMultiplier();
      return FOLLOW_SPEED_BASE * multiplier;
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
      if (fairy.isFlyingDetour(owner)) return false;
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
