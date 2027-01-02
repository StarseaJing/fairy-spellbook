package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.Goal.Flag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 游荡模式：在游荡中心附近随机挑点慢速飞。
 * 跟随模式下飞进主人的 followDistance 范围后也交给这个目标接管，
 * 把主人当前位置当作游荡中心，用同样的慢速随机飞，直到再次超出范围再交还给跟随目标。
 */
public class FairyWanderGoal extends Goal {
   private static final double WANDER_SPEED = 0.9;
   private static final double RETURN_SPEED = 1.2;
   private static final double FOLLOW_RADIUS_RATIO = 0.6;
   /** 跟随模式在主人身边悬停时，尽量浮在主人脚上方的高度（格）。 */
   private static final double FOLLOW_HOVER_HEIGHT = 0.6;
   /** 跟随模式非战斗时，和主人允许的最大高度差（格）。 */
   private static final double FOLLOW_MAX_Y_DIFF = 1.0;
   /** 跟随模式在主人身边时上下飞的幅度（格），比自由游荡小得多。 */
   private static final double FOLLOW_Y_AMPLITUDE = 0.5;
   private final TamableFairyEntity fairy;
   private final FairyFlightNavigator flight;
   private int cooldown;
   private Vec3 detour;
   private double detourSpeed;
   private int detourDeadline;

   @Override
   public boolean requiresUpdateEveryTick() {
      return true;
   }

   public FairyWanderGoal(TamableFairyEntity fairy) {
      this.fairy = fairy;
      this.flight = new FairyFlightNavigator(fairy);
      this.setFlags(EnumSet.of(Flag.MOVE));
   }

   public boolean canUse() {
      if (this.fairy.isSinging() || this.fairy.isFairySitting() || this.fairy.getTarget() != null) {
         return false;
      }

      if (!this.fairy.isTame()) {
         // 无主（被解雇）的妖精平时也像游荡模式一样在附近慢飞。
         return true;
      }

      return this.fairy.isFairyWandering() || this.followNearOwner() != null;
   }

   public boolean canContinueToUse() {
      return this.canUse();
   }

   @Nullable
   private Player followNearOwner() {
      if (this.fairy.getBehaviour() != 0 || this.fairy.isFairySitting() || this.fairy.getTarget() != null) {
         return null;
      }

      if (!(this.fairy.getOwner() instanceof Player owner)) {
         return null;
      }

      if (!owner.isAlive() || owner.level() != this.fairy.level()) {
         return null;
      }

      return (double)this.fairy.distanceTo(owner) <= FairyFollowOwnerGoal.followDistance() ? owner : null;
   }

   public void start() {
      this.cooldown = 0;
      this.setHovering();
   }

   public void stop() {
      detour = null;
      flight.reset();
      this.fairy.getNavigation().stop();
   }

   public void tick() {
      FairyState state = this.fairy.getFairyState();
      this.setHovering();
      if (detour != null) {
         if (fairy.isTame() && fairy.tickCount < detourDeadline && fairy.position().distanceToSqr(detour) > 0.04) {
            flyDetour();
            return;
         }
         detour = null;
         flight.reset();
         flight.move(Vec3.ZERO);
      }
      Player nearOwner = this.followNearOwner();
      // 跟随模式下贴着主人漫游的飞行速度同样按妖精的跟随倍率。
      double followSpeedScale = nearOwner != null ? this.fairy.getFollowFlightSpeedMultiplier() : 1.0;
      Vec3 center;
      double radius;
      if (nearOwner != null) {
         center = new Vec3(nearOwner.getX(), nearOwner.getY(), nearOwner.getZ());
         radius = Math.max(1.5, Math.min((double)state.getWanderRadius(), FairyFollowOwnerGoal.followDistance() * FOLLOW_RADIUS_RATIO));
      } else {
         center = state.getWanderCenter();
         if (center == null) {
            state.setWanderCenter(this.fairy.getX(), this.fairy.getY(), this.fairy.getZ());
            center = state.getWanderCenter();
         }

         radius = Math.max(2.0, (double)state.getWanderRadius());
      }

      if (center != null) {
         Vec3 home = nearOwner != null ? flight.anchor(nearOwner, FOLLOW_HOVER_HEIGHT) : center.add(0, 1, 0);
         if (nearOwner != null && Math.abs(this.fairy.getY() - nearOwner.getY()) > FOLLOW_MAX_Y_DIFF) {
            // 跟随状态且非战斗：高度差超过 1 格就先飞回主人身边的高度附近。
            this.cooldown = 0;
            this.moveTo(home.x, home.y, home.z, RETURN_SPEED * followSpeedScale);
            return;
         }

         if (this.fairy.position().distanceTo(center) > radius + 1.0) {
            this.cooldown = 0;
            this.moveTo(home.x, home.y, home.z, RETURN_SPEED * followSpeedScale);
         } else if (this.cooldown > 0) {
            this.cooldown--;
         } else {
            // 逐刻控制过门飞行，原来的随机目标每两刻更新一次。
            this.cooldown = 2 * (20 + this.fairy.getRandom().nextInt(36));
            double angle = this.fairy.getRandom().nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(this.fairy.getRandom().nextDouble()) * radius;
            double x = center.x + Math.cos(angle) * distance;
            double z = center.z + Math.sin(angle) * distance;
            double y = nearOwner != null
               ? home.y + (this.fairy.getRandom().nextDouble() - 0.5) * FOLLOW_Y_AMPLITUDE
               : home.y + (this.fairy.getRandom().nextDouble() - 0.5) * 3.0;
            Vec3 point = new Vec3(x, y, z);
            // 近身游荡不能挑到墙的另一边，否则会在游荡和跟随之间来回切换。
            if (nearOwner == null ? this.canGoTo(x, y, z) : flight.direct(point) && flight.clear(home, point)) {
               this.moveTo(x, y, z, WANDER_SPEED * followSpeedScale);
            } else {
               this.moveTo(home.x, home.y, home.z, RETURN_SPEED * followSpeedScale);
            }
         }
      }
   }

   private void moveTo(double x, double y, double z, double speed) {
      Vec3 point = new Vec3(x, y, z);
      if (fairy.isTame() && !flight.direct(point)) {
         // 游荡中心上方一格可能贴到低矮天花板。仅在直线受阻时交给立体寻路。
         Vec3 low = point.add(0, -0.75, 0);
         detour = !flight.fits(point) && flight.fits(low) ? low : point;
         detourSpeed = Math.min(0.8, speed * fairy.getAttributeValue(Attributes.FLYING_SPEED));
         detourDeadline = fairy.tickCount + 160;
         flyDetour();
      } else {
         this.fairy.getNavigation().moveTo(x, y, z, speed);
      }
   }

   private void flyDetour() {
      flight.move(flight.velocity(detour, detourSpeed));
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
