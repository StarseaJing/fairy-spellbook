package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.event.FairyEvents;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.EntityFairy;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;

/**
 * 野生女仆妖精的“安抚”行为：
 * 玩家手里拿着配置里的驯服物品时，野生妖精不攻击、看着该玩家并跟着他走；
 * 玩家主动打她之后，一段时间内她会还手（ provoke ），不再被该玩家安抚。
 */
public class FairyPacifyGoal extends Goal {
   private static final double SEARCH_RANGE = 16.0;
   private static final double FOLLOW_START_DISTANCE = 3.5;
   private static final double FOLLOW_STOP_DISTANCE = 2.0;
   private static final double KEEP_RANGE = 24.0;
   /** 玩家主动攻击后，妖精记仇多久（tick）：60 秒。 */
   private static final long PROVOKE_TICKS = 1200L;
   private static final String PROVOKED_TAG = "FairyPacifyProvoked";

   private final EntityFairy fairy;
   @Nullable
   private Player pacifyingPlayer;

   public FairyPacifyGoal(EntityFairy fairy) {
      this.fairy = fairy;
      this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
   }

   /** 玩家手上是不是拿着驯服物品。 */
   private static boolean holdsTamingItem(Player player) {
      return FairyEvents.isTamingItem(player.getMainHandItem()) || FairyEvents.isTamingItem(player.getOffhandItem());
   }

   /** 这个玩家现在能不能安抚这只野生妖精（拿着驯服物品，且最近没被这只妖精记仇）。 */
   public static boolean isPacifying(EntityFairy fairy, Player player) {
      return player.isAlive() && !player.isSpectator() && holdsTamingItem(player) && !isProvoked(fairy, player);
   }

   /** 妖精现在是否处于被某个玩家安抚的状态。 */
   public static boolean isPacified(EntityFairy fairy) {
      return findPacifyingPlayer(fairy) != null;
   }

   public static boolean isProvoked(EntityFairy fairy, Player player) {
      CompoundTag data = fairy.getPersistentData().getCompound(PROVOKED_TAG);
      long until = data.getLong(player.getStringUUID());
      return until > fairy.level().getGameTime();
   }

   /** 玩家主动打了这只妖精：记仇一段时间，让她还手。 */
   public static void provoke(EntityFairy fairy, Player player) {
      CompoundTag data = fairy.getPersistentData().getCompound(PROVOKED_TAG);
      data.putLong(player.getStringUUID(), fairy.level().getGameTime() + PROVOKE_TICKS);
      fairy.getPersistentData().put(PROVOKED_TAG, data);
      if (fairy.getTarget() == null) {
         fairy.setTarget(player);
      }
   }

   @Nullable
   public static Player findPacifyingPlayer(EntityFairy fairy) {
      Player nearest = null;
      double best = SEARCH_RANGE * SEARCH_RANGE;

      for (Player player : fairy.level().players()) {
         if (isPacifying(fairy, player)) {
            double distanceSqr = fairy.distanceToSqr(player);
            if (distanceSqr <= best) {
               best = distanceSqr;
               nearest = player;
            }
         }
      }

      return nearest;
   }

   public boolean canUse() {
      this.pacifyingPlayer = findPacifyingPlayer(this.fairy);
      return this.pacifyingPlayer != null;
   }

   public boolean canContinueToUse() {
      if (this.pacifyingPlayer == null || !this.pacifyingPlayer.isAlive() || this.pacifyingPlayer.isSpectator()) {
         return false;
      } else if (!isPacifying(this.fairy, this.pacifyingPlayer)) {
         return false;
      } else {
         return this.fairy.distanceToSqr(this.pacifyingPlayer) <= KEEP_RANGE * KEEP_RANGE;
      }
   }

   public void start() {
      this.fairy.setTarget(null);
   }

   public boolean requiresUpdateEveryTick() {
      return true;
   }

   public void tick() {
      Player player = this.pacifyingPlayer;
      if (player != null) {
         if (this.fairy.getTarget() != null) {
            this.fairy.setTarget(null);
         }

         this.fairy.getLookControl().setLookAt(player, 30.0F, 30.0F);
         double distanceSqr = this.fairy.distanceToSqr(player);
         if (distanceSqr > FOLLOW_START_DISTANCE * FOLLOW_START_DISTANCE) {
            this.fairy.getNavigation().moveTo(player, 1.0);
         } else if (distanceSqr < FOLLOW_STOP_DISTANCE * FOLLOW_STOP_DISTANCE) {
            this.fairy.getNavigation().stop();
         }
      }
   }

   public void stop() {
      this.pacifyingPlayer = null;
      this.fairy.getNavigation().stop();
   }
}
