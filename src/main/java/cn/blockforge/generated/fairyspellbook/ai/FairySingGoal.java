package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 「生灵颂歌」期间歌唱中的女仆妖精：
 * <ul>
 *   <li>起唱时如果离主人超过 7 格，会主动飞到主人身边、停在主人上方 1~5 格的高度歌唱；</li>
 *   <li>起唱时本来就在 7 格内的，直接停在原地歌唱，不会主动躲开主人，玩家可以走近观察；</li>
 *   <li>停留期间专注静止，只面向主人；只有当主人跑出 16 格外时才会再次飞到主人身边；</li>
 *   <li>和身边其他歌唱中的妖精靠得太近（小于 0.5 格）时互相推开，避免重叠。</li>
 * </ul>
 */
public class FairySingGoal extends Goal {
   /** 起唱时超过这个距离（格）就飞到主人身边。 */
   public static final double START_RELOCATE_DISTANCE = 7.0;
   /** 停在原地歌唱时，主人跑出这个距离（格）才会再飞过来。 */
   public static final double FOLLOW_RELOCATE_DISTANCE = 16.0;
   /** 停在主人上方的高度范围（相对主人脚底，格）。 */
   public static final double MIN_Y_OFFSET = 1.0;
   public static final double MAX_Y_OFFSET = 5.0;
   /** 飞到主人身边后停留的水平半径（格）。 */
   private static final double PARK_RADIUS = 3.5;
   /** 到达目标点的判定距离（格）。 */
   private static final double ARRIVE_DISTANCE = 0.35;
   private static final double FLIGHT_SPEED = 0.32;
   /** 和其他歌唱妖精保持的最小距离（格）。 */
   public static final double MIN_FAIRY_DISTANCE = 0.5;
   private static final float TURN_STEP_YAW = 12.0F;
   private static final float TURN_STEP_PITCH = 8.0F;
   private final TamableFairyEntity fairy;
   /** 是否正在飞向主人身边的停留点。 */
   private boolean relocating;
   /** 停留点相对主人的水平方向（弧度），起飞时定下来避免绕圈。 */
   private double parkAngle;
   /** 停留点相对主人的高度偏移（1~5 格之间）。 */
   private double parkYOffset = MIN_Y_OFFSET;

   public FairySingGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   public boolean canUse() {
      // 处于「待机」状态的妖精唱歌时保持原地不动，不参与飞行和跟随。
      return this.fairy.isTame()
         && this.fairy.isSinging()
         && !this.fairy.isFairySitting()
         && this.resolveOwner() != null;
   }

   public boolean canContinueToUse() {
      return this.fairy.isTame()
         && this.fairy.isSinging()
         && !this.fairy.isFairySitting()
         && this.resolveOwner() != null;
   }

   public void start() {
      this.fairy.getNavigation().stop();
      this.setHovering();
      Player owner = this.resolveOwner();
      if (owner != null && (double)this.fairy.distanceTo(owner) > START_RELOCATE_DISTANCE) {
         this.beginRelocate(owner);
      } else {
         // 起唱时就在 7 格以内：直接停在原地，允许玩家靠近观察。
         this.relocating = false;
         this.stopMoving();
      }
   }

   public void stop() {
      this.relocating = false;
      this.fairy.getNavigation().stop();
   }

   public void tick() {
      this.setHovering();
      Player owner = this.resolveOwner();
      if (owner == null) {
         return;
      }

      this.faceOwner(owner);
      if (this.relocating) {
         this.tickRelocate(owner);
         return;
      }

      // 停在原地专心歌唱；只有主人跑出 16 格以外才再次飞过去。
      if ((double)this.fairy.distanceTo(owner) > FOLLOW_RELOCATE_DISTANCE) {
         this.beginRelocate(owner);
         this.tickRelocate(owner);
         return;
      }

      this.tickStationary();
   }

   /** 选定主人身边的一个停留点：水平方向沿当前相对方向，高度按实体编号固定在 1~5 格之间。 */
   private void beginRelocate(Player owner) {
      double dx = (double)this.fairy.getX() - owner.getX();
      double dz = (double)this.fairy.getZ() - owner.getZ();
      this.parkAngle = dx * dx + dz * dz < 0.0001
         ? (double)this.fairy.getId() * 137.508 * Math.PI / 180.0
         : Math.atan2(dz, dx);
      int seed = Math.floorMod(this.fairy.getId(), 9);
      this.parkYOffset = MIN_Y_OFFSET + (double)seed / 8.0 * (MAX_Y_OFFSET - MIN_Y_OFFSET);
      this.relocating = true;
   }

   private void tickRelocate(Player owner) {
      Vec3 position = this.fairy.position();
      Vec3 target = this.parkingSpot(owner);
      double distance = position.distanceTo(target);
      if (distance <= ARRIVE_DISTANCE) {
         this.relocating = false;
         this.stopMoving();
         return;
      }

      Vec3 delta = target.subtract(position);
      double step = Math.min(FLIGHT_SPEED, distance * 0.35);
      Vec3 velocity = delta.scale(step / Math.max(distance, 0.0001));
      velocity = velocity.add(this.separationFromOtherSingers());
      this.applyVelocity(velocity, position);
   }

   /** 停在原地：清掉速度保持静止，只在和别的歌唱妖精重叠时稍微推开一点。 */
   private void tickStationary() {
      Vec3 separation = this.separationFromOtherSingers();
      if (separation.lengthSqr() < 1.0E-6) {
         this.stopMoving();
         return;
      }

      this.applyVelocity(separation, this.fairy.position());
   }

   private Vec3 parkingSpot(Player owner) {
      double x = owner.getX() + Math.cos(this.parkAngle) * PARK_RADIUS;
      double z = owner.getZ() + Math.sin(this.parkAngle) * PARK_RADIUS;
      double y = owner.getY() + Mth.clamp(this.parkYOffset, MIN_Y_OFFSET, MAX_Y_OFFSET);
      if (this.canGoTo(x, y, z)) {
         return new Vec3(x, y, z);
      }

      // 斜前方被挡住时，在 1~5 格高度里找一个能站的位置；都不行就停在主人头顶附近。
      for (double offset = MIN_Y_OFFSET; offset <= MAX_Y_OFFSET; offset += 0.5) {
         double candidateY = owner.getY() + offset;
         if (this.canGoTo(x, candidateY, z)) {
            return new Vec3(x, candidateY, z);
         }
      }

      double aboveY = owner.getY() + Mth.clamp(this.parkYOffset, MIN_Y_OFFSET, MAX_Y_OFFSET);
      if (this.canGoTo(owner.getX(), aboveY, owner.getZ())) {
         return new Vec3(owner.getX(), aboveY, owner.getZ());
      }

      return new Vec3(x, y, z);
   }

   private void applyVelocity(Vec3 velocity, Vec3 position) {
      double length = velocity.length();
      if (length < 1.0E-4) {
         this.stopMoving();
         return;
      }

      if (length > FLIGHT_SPEED * 1.6) {
         velocity = velocity.scale(FLIGHT_SPEED * 1.6 / length);
      }

      this.idleMoveControl();
      if (this.canGoTo(position.x + velocity.x, position.y + velocity.y, position.z + velocity.z)) {
         this.fairy.setDeltaMovement(velocity);
      } else if (this.canGoTo(position.x + velocity.x, position.y + velocity.y + 0.6, position.z + velocity.z)) {
         this.fairy.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.05), velocity.z);
      } else if (this.canGoTo(position.x + velocity.x, position.y + velocity.y + 1.2, position.z + velocity.z)) {
         this.fairy.setDeltaMovement(velocity.x, Math.max(velocity.y, 0.08), velocity.z);
      } else {
         this.fairy.setDeltaMovement(velocity.x * 0.25, 0.04, velocity.z * 0.25);
      }
   }

   /** 和其他歌唱中的女仆妖精靠得太近（小于 0.5 格）时互相推开。 */
   private Vec3 separationFromOtherSingers() {
      List<TamableFairyEntity> others = this.fairy
         .level()
         .getEntitiesOfClass(
            TamableFairyEntity.class,
            this.fairy.getBoundingBox().inflate(MIN_FAIRY_DISTANCE + 0.5),
            other -> other != this.fairy && other.isSinging()
         );
      Vec3 push = Vec3.ZERO;

      for (TamableFairyEntity other : others) {
         Vec3 offset = this.fairy.position().subtract(other.position());
         double distance = offset.length();
         if (distance >= MIN_FAIRY_DISTANCE) {
            continue;
         }

         if (distance < 0.02) {
            // 完全重合时按实体编号挑一个固定方向推开，避免抖动。
            double angle = (double)this.fairy.getId() * 1.7 % (Math.PI * 2.0);
            offset = new Vec3(Math.cos(angle), 0.05, Math.sin(angle));
         } else {
            offset = offset.scale(1.0 / distance);
         }

         push = push.add(offset.scale((MIN_FAIRY_DISTANCE - distance) * 0.8 + 0.06));
      }

      return push;
   }

   private Player resolveOwner() {
      if (this.fairy.getOwner() instanceof Player owner && owner.isAlive() && owner.level() == this.fairy.level()) {
         return owner;
      }

      return null;
   }

   private void faceOwner(Player owner) {
      double dx = owner.getX() - this.fairy.getX();
      double dy = owner.getEyeY() - this.fairy.getEyeY();
      double dz = owner.getZ() - this.fairy.getZ();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (horizontal < 1.0E-4 && Math.abs(dy) < 1.0E-4) {
         return;
      }

      float wantYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float wantPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(0.001, horizontal))));
      wantPitch = Mth.clamp(wantPitch, -35.0F, 35.0F);
      float yaw = this.fairy.getYRot();
      float nextYaw = yaw + Mth.clamp(Mth.wrapDegrees(wantYaw - yaw), -TURN_STEP_YAW, TURN_STEP_YAW);
      float headYaw = this.fairy.getYHeadRot();
      float nextHeadYaw = headYaw + Mth.clamp(Mth.wrapDegrees(wantYaw - headYaw), -TURN_STEP_YAW * 1.5F, TURN_STEP_YAW * 1.5F);
      float pitch = this.fairy.getXRot();
      float nextPitch = pitch + Mth.clamp(wantPitch - pitch, -TURN_STEP_PITCH, TURN_STEP_PITCH);
      this.fairy.setYRot(nextYaw);
      this.fairy.setYHeadRot(nextHeadYaw);
      this.fairy.yBodyRot = nextYaw;
      this.fairy.setXRot(nextPitch);
      this.fairy.getLookControl().setLookAt(owner, 30.0F, 30.0F);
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

   private void stopMoving() {
      this.idleMoveControl();
      this.fairy.setDeltaMovement(Vec3.ZERO);
   }

   private boolean canGoTo(double x, double y, double z) {
      AABB box = this.fairy.getBoundingBox().move(x - this.fairy.getX(), y - this.fairy.getY(), z - this.fairy.getZ());
      return this.fairy.level().noCollision(this.fairy, box);
   }

   private void setHovering() {
      if (!this.fairy.isNoGravity()) {
         this.fairy.setNoGravity(true);
      }
   }
}
