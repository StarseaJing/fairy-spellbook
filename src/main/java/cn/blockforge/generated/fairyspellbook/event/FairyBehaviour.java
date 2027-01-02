package cn.blockforge.generated.fairyspellbook.event;

import cn.blockforge.generated.fairyspellbook.ai.FairyFollowOwnerGoal;
import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyAggro;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SpecialFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import cn.blockforge.generated.fairyspellbook.spell.PerfectFreezeSpell;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellData;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

public final class FairyBehaviour {
   private static final int CAST_CHECK_INTERVAL = 4;
   private static final int AUTO_ATTACK_CHECK_INTERVAL = 10;
   private static final int GUARD_CHECK_INTERVAL = 4;
   private static final double GUARD_RANGE = 10.0;
   private static final int POWER_SYNC_INTERVAL = 20;
   public static final double COMBAT_RANGE = 32.0;
   private static final double RANGED_CAST_RANGE = 24.0;
   private static final double MELEE_CAST_RANGE = 3.5;
   private static final double ALLY_SEARCH_RANGE = 24.0;
   private static final long CAST_FAIL_COOLDOWN = 40L;
   private static final long MELEE_RETREAT_TICKS = 40L;
   private static final long MELEE_DASH_TICKS = 80L;
   /** 待机随机视线：两次换方向之间至少隔这么多 tick，再随机多等 0~IDLE_LOOK_RANDOM_SPAN tick。 */
   private static final int IDLE_LOOK_MIN_INTERVAL = 30;
   private static final int IDLE_LOOK_RANDOM_SPAN = 120;
   /** 待机随机视线：一次最多转多少度（以当前朝向为基准左右偏移）。 */
   private static final float IDLE_RANDOM_YAW_SPAN = 150.0F;
   private static final float IDLE_RANDOM_PITCH_SPAN = 15.0F;
   private static final float BODY_TURN_STEP = 6.0F;
   private static final float HEAD_TURN_STEP = 12.0F;
   private static final float PITCH_TURN_STEP = 9.0F;
   /** 唱歌待机时只转头不转身，头相对身体最多转这么多度。 */
   private static final float SONG_LOOK_HEAD_LIMIT = 85.0F;
   private static final double LOW_HEALTH_SELF_HEAL_PRIORITY = 0.2;
   /** 玩家手里拿着驯服物品时，驯服后的妖精会转头看着他。 */
   private static final double TAME_ITEM_LOOK_RANGE = 16.0;

   private FairyBehaviour() {
   }

   /**
    * 正在唱「生灵颂歌」的女仆妖精：停掉所有战斗/施法/随机移动，
    * 只保留歌唱该做的事（具体走位交给 {@code FairySingGoal}）。
    */
   private static void tickSinging(TamableFairyEntity fairy, ServerLevel level) {
      long now = level.getGameTime();
      FairyState state = fairy.getFairyState();
      if (fairy.isFairySitting()) {
         // 待机中的妖精唱歌时依旧保持原地待机：不解除待机、不飘起来、也不跟随。
         if (!fairy.isNoAi()) {
            fairy.setNoAi(true);
         }

         if (fairy.isNoGravity()) {
            fairy.setNoGravity(false);
         }

         tickIdleRest(fairy, level);
      } else {
         if (fairy.isNoAi()) {
            fairy.setNoAi(false);
         }

         if (!fairy.isNoGravity()) {
            fairy.setNoGravity(true);
         }
      }

      if (state.isContinuousCasting()) {
         FairySpellCaster.interruptContinuousCast(fairy, state, now);
      }

      if (state.isMultiCasting()) {
         FairySpellCaster.interruptMultiCast(fairy, state, now);
      }

      fairy.clearTarget();
      fairy.setCombatLocked(false);
      state.setStance(0, 0L);
      // 唱歌期间施法妖精召出来的召唤物，仍然照旧的规则自动回收。
      if (!FairySuppressionZone.suppresses(fairy)) {
         FairySpellCaster.tickSummonSession(fairy, state, level, now);
      }
   }

   public static void tick(TamableFairyEntity fairy, ServerLevel level) {
      if (fairy.isSinging()) {
         tickSinging(fairy, level);
         return;
      }

      if (fairy.isTame()) {
         UUID ownerId = fairy.getOwnerUUID();
         if (ownerId != null) {
            FairyState state = fairy.getFairyState();
            long now = level.getGameTime();
            int staggeredTick = fairy.tickCount + fairy.getId();
            if (staggeredTick % 20 == 0) {
               FairySpellCaster.syncSpellPowerMultiplier(fairy, state);
            }

            boolean suppressed = FairySuppressionZone.suppresses(fairy);
            if (fairy.isFairySitting()) {
               if (!fairy.isNoAi()) {
                  fairy.setNoAi(true);
               }

               // 待机仍允许下方辅助槽对自己或队友施法，不能在起手后的下一刻就将其打断。
               boolean interrupt = suppressed
                  || (state.isContinuousCasting() && state.getContinuousCast().getSlot() < FairyState.COMBAT_SLOT_COUNT)
                  || (state.isMultiCasting() && state.getMultiCast().getSlot() < FairyState.COMBAT_SLOT_COUNT);
               if (interrupt) {
                  FairySpellCaster.interruptContinuousCast(fairy, state, now);
                  FairySpellCaster.interruptMultiCast(fairy, state, now);
               }

               fairy.clearTarget();
               fairy.setCombatLocked(false);
               state.setStance(0, 0L);
               tickIdleRest(fairy, level);
               if (!suppressed) {
                  FairySpellCaster.tickSummonSession(fairy, state, level, now);
               }
               if (!suppressed && state.isContinuousCasting()) {
                  FairySpellCaster.tickContinuousCast(fairy, state, level);
               } else if (!suppressed && state.isMultiCasting()) {
                  FairySpellCaster.tickMultiCast(fairy, state, level);
               } else if (!suppressed && staggeredTick % 4 == 0) {
                  Player sittingOwner = resolveSameLevelOwner(level, ownerId);
                  if (sittingOwner != null) {
                     trySittingSupport(fairy, state, sittingOwner, now);
                  }
               }
            } else {
               if (fairy.isNoAi()) {
                  fairy.setNoAi(false);
                  fairy.setNoGravity(true);
               }

               Player owner = resolveSameLevelOwner(level, ownerId);
               if (suppressed) {
                  if (state.isContinuousCasting()) {
                     FairySpellCaster.interruptContinuousCast(fairy, state, now);
                  }

                  if (state.isMultiCasting()) {
                     FairySpellCaster.interruptMultiCast(fairy, state, now);
                  }

                  fairy.clearTarget();
                  fairy.setCombatLocked(false);
                  state.setStance(0, 0L);
               } else {
                  if (!(fairy instanceof CirnoEntity cirno && cirno.isChantingPerfectFreeze())
                     && !fairy.isFairyWandering() && owner != null && shouldReturnToOwner(fairy, owner)
                     && FairyFollowOwnerGoal.trySafeTeleportToOwner(fairy, owner)) {
                     if (state.isContinuousCasting()) {
                        FairySpellCaster.interruptContinuousCast(fairy, state, now);
                     }

                     if (state.isMultiCasting()) {
                        FairySpellCaster.interruptMultiCast(fairy, state, now);
                     }

                     state.setStance(FairyState.STANCE_ORBIT, 0L);
                  }

                  LivingEntity target = fairy.resolveCombatTarget(level);
                  if (owner != null) {
                     target = assistOwner(fairy, owner, target);
                  }
                  if (staggeredTick % GUARD_CHECK_INTERVAL == 0) {
                     if (target == null && !state.isAutoAttackEnabled()) {
                        target = pickGuardThreat(fairy, owner);
                     } else if (target != null && owner != null && FairyHelper.isAttackableTarget(owner)
                        && FairyAggro.inRange(fairy.distanceToSqr(owner)) && !fairy.hasLineOfSight(target)) {
                        // 有可见的近身威胁才打断隔墙追击，否则保留绕行中的路线。
                        LivingEntity threat = pickThreatNear(fairy, owner, true);
                        if (threat != null) target = threat;
                     }
                  }

                  if (target == null && state.isAutoAttackEnabled() && staggeredTick % AUTO_ATTACK_CHECK_INTERVAL == 0) {
                     target = pickAutoAttackTarget(fairy);
                  }

                  if (target == null && !state.isMultiCasting() && !state.isContinuousCasting()) {
                     state.setStance(0, 0L);
                  }

                  fairy.setCombatLocked(target != null);
                  if (target != null) {
                     state.setLastCombatTick(now);
                  }

                  if (state.isMultiCasting()) {
                     FairySpellCaster.tickMultiCast(fairy, state, level);
                  } else if (state.isContinuousCasting()) {
                     FairySpellCaster.tickContinuousCast(fairy, state, level);
                  } else if (fairy instanceof SpecialFairyEntity || staggeredTick % 4 == 0) {
                     tryCast(fairy, state, level, owner, target);
                  }

                  FairySpellCaster.tickSummonSession(fairy, state, level, now);
               }
            }
         }

         if (!fairy.isFairySitting()) {
            tickTamingItemLook(fairy, level);
         }
      } else {
         tickOwnerless(fairy, level);
      }
   }

   /** 驯服后的女仆妖精会被玩家手里的驯服物品吸引，转头看着他。 */
   private static void tickTamingItemLook(TamableFairyEntity fairy, ServerLevel level) {
      lookAtTamingItemHolder(fairy, level);
   }

   /** 有玩家拿着驯服物品时转头盯着他，返回是否已经转头。 */
   private static boolean lookAtTamingItemHolder(TamableFairyEntity fairy, ServerLevel level) {
      if (fairy.getTarget() != null) {
         return false;
      }

      Player holder = findTamingItemHolder(fairy, level);
      if (holder == null) {
         return false;
      }

      lookAt(fairy, holder, false, 180.0F);
      return true;
   }

   /** 让妖精转头（可选连身体一起转）看着某个玩家，每 tick 按限制角度慢慢转过去。 */
   private static void lookAt(TamableFairyEntity fairy, Player player, boolean turnBody, float headLimit) {
      double dx = player.getX() - fairy.getX();
      double dz = player.getZ() - fairy.getZ();
      double dy = player.getEyeY() - fairy.getEyeY();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (horizontal < 0.001 && Math.abs(dy) < 0.001) {
         return;
      }

      float wantYaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      float wantPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.max(0.001, horizontal))));
      wantPitch = Mth.clamp(wantPitch, -45.0F, 45.0F);

      if (turnBody) {
         float yaw = fairy.getYRot();
         float nextYaw = yaw + Mth.clamp(Mth.wrapDegrees(wantYaw - yaw), -BODY_TURN_STEP, BODY_TURN_STEP);
         fairy.setYRot(nextYaw);
         fairy.yBodyRot = nextYaw;
      }

      float bodyYaw = turnBody ? fairy.getYRot() : fairy.yBodyRot;
      float headGoal = bodyYaw + Mth.clamp(Mth.wrapDegrees(wantYaw - bodyYaw), -headLimit, headLimit);
      float headYaw = fairy.getYHeadRot();
      fairy.setYHeadRot(headYaw + Mth.clamp(Mth.wrapDegrees(headGoal - headYaw), -HEAD_TURN_STEP, HEAD_TURN_STEP));

      float pitch = fairy.getXRot();
      fairy.setXRot(pitch + Mth.clamp(wantPitch - pitch, -PITCH_TURN_STEP, PITCH_TURN_STEP));
   }

   /** 正在唱歌且处于待机状态时，转头看着唱歌的玩家（主人）；找不到人返回 false。 */
   private static boolean lookAtSongPlayer(TamableFairyEntity fairy, ServerLevel level) {
      Player target = null;
      if (fairy.getOwner() instanceof Player owner && owner.isAlive() && owner.level() == level) {
         target = owner;
      }

      if (target == null) {
         double best = Double.MAX_VALUE;
         for (Player player : level.getEntitiesOfClass(Player.class, fairy.getBoundingBox().inflate(TAME_ITEM_LOOK_RANGE))) {
            if (!player.isAlive() || player.isSpectator()) {
               continue;
            }

            double distance = fairy.distanceToSqr(player);
            if (distance < best) {
               best = distance;
               target = player;
            }
         }
      }

      if (target == null) {
         return false;
      }

      // 唱歌时身体保持专注静止，只转头看人。
      lookAt(fairy, target, false, SONG_LOOK_HEAD_LIMIT);
      return true;
   }

   @Nullable
   private static Player findTamingItemHolder(TamableFairyEntity fairy, ServerLevel level) {
      // 每五刻错峰重选，仍逐刻校验双手、距离与存活并更新头部朝向。空结果也缓存。
      if (!fairy.needsTemptationScan()) {
         UUID id = fairy.getTemptingPlayer();
         if (id == null) return null;
         if (level.getEntity(id) instanceof Player player && isTempting(fairy, player)
            && fairy.getBoundingBox().inflate(TAME_ITEM_LOOK_RANGE).intersects(player.getBoundingBox())) {
            return player;
         }
      }
      Player best = null;
      double bestDistance = Double.MAX_VALUE;
      for (Player player : level.getEntitiesOfClass(Player.class, fairy.getBoundingBox().inflate(TAME_ITEM_LOOK_RANGE))) {
         if (!isTempting(fairy, player)) continue;
         double distance = fairy.distanceToSqr(player);
         if (distance < bestDistance) {
            bestDistance = distance;
            best = player;
         }
      }
      fairy.cacheTemptingPlayer(best);
      return best;
   }

   private static boolean isTempting(TamableFairyEntity fairy, Player player) {
      return player.isAlive() && !player.isSpectator()
         && (fairy.isTemptingItemFor(player.getMainHandItem()) || fairy.isTemptingItemFor(player.getOffhandItem()));
   }

   /** 无主（被解雇）的妖精：平时自己游荡，被谁打了就把谁当目标还手。 */
   private static void tickOwnerless(TamableFairyEntity fairy, ServerLevel level) {
      FairyState state = fairy.getFairyState();
      long now = level.getGameTime();
      int staggeredTick = fairy.tickCount + fairy.getId();
      if (staggeredTick % 20 == 0) {
         FairySpellCaster.syncSpellPowerMultiplier(fairy, state);
      }

      if (fairy.isNoAi()) {
         fairy.setNoAi(false);
         fairy.setNoGravity(true);
      }

      if (FairySuppressionZone.suppresses(fairy)) {
         if (state.isContinuousCasting()) {
            FairySpellCaster.interruptContinuousCast(fairy, state, now);
         }

         if (state.isMultiCasting()) {
            FairySpellCaster.interruptMultiCast(fairy, state, now);
         }

         fairy.clearTarget();
         fairy.setCombatLocked(false);
         state.setStance(0, 0L);
         return;
      }

      LivingEntity target = fairy.resolveCombatTarget(level);
      if (target == null && !(fairy instanceof CirnoEntity) && state.isAutoAttackEnabled() && staggeredTick % AUTO_ATTACK_CHECK_INTERVAL == 0) {
         target = pickAutoAttackTarget(fairy);
      }

      if (target == null && !state.isMultiCasting() && !state.isContinuousCasting()) {
         state.setStance(0, 0L);
      }

      fairy.setCombatLocked(target != null);
      if (target != null) {
         state.setLastCombatTick(now);
      }

      if (state.isMultiCasting()) {
         FairySpellCaster.tickMultiCast(fairy, state, level);
      } else if (state.isContinuousCasting()) {
         FairySpellCaster.tickContinuousCast(fairy, state, level);
      } else if (fairy instanceof SpecialFairyEntity || staggeredTick % 4 == 0) {
         tryCast(fairy, state, level, null, target);
      }

      FairySpellCaster.tickSummonSession(fairy, state, level, now);
   }

   @Nullable
   private static Player resolveSameLevelOwner(ServerLevel level, UUID ownerId) {
      if (level.getEntity(ownerId) instanceof Player player && FairyHelper.isCombatAlive(player)) {
         return player;
      }

      Player byUuid = level.getPlayerByUUID(ownerId);
      return byUuid != null && FairyHelper.isCombatAlive(byUuid) ? byUuid : null;
   }

   @Nullable
   private static LivingEntity pickAutoAttackTarget(TamableFairyEntity fairy) {
      double range = Math.max(4.0, (Double)FairyConfig.AUTO_ATTACK_RANGE.get());
      List<LivingEntity> candidates = fairy.level()
         .getEntitiesOfClass(
            LivingEntity.class,
            fairy.getBoundingBox().inflate(range),
            entity -> entity instanceof Enemy && fairy.distanceToSqr(entity) <= range * range
               && fairy.canEngage(entity) && !FairyConfig.isAutoAttackBlacklisted(entity.getType())
         );
      LivingEntity best = null;
      double bestDistance = Double.MAX_VALUE;

      for (LivingEntity candidate : candidates) {
         if (fairy.hasLineOfSight(candidate)) {
            double distance = fairy.distanceToSqr(candidate);
            if (distance < bestDistance) {
               bestDistance = distance;
               best = candidate;
            }
         }
      }

      return best != null && fairy.trySetAutoAttackTarget(best) ? best : null;
   }

   private static void tickIdleRest(TamableFairyEntity fairy, ServerLevel level) {
      if (fairy.isNoGravity()) {
         fairy.setNoGravity(false);
      }

      fairy.setDeltaMovement(0.0, 0.0, 0.0);
      fairy.getNavigation().stop();
      if (landOnGround(fairy)) {
         fairy.setOnGround(true);
      }

      fairy.resetFallDistance();
      // 待机时的视线优先级：唱歌中盯着唱歌的玩家；玩家拿着驯服物品时盯着他；都没有才随机转头。
      if (fairy.isSinging() && lookAtSongPlayer(fairy, level)) {
         return;
      }

      if (lookAtTamingItemHolder(fairy, level)) {
         return;
      }

      tickRandomIdleLook(fairy);
   }

   /** 待机时随机转头和转身：换方向的时间间隔和方向都是现抽的随机数，不是固定隔几秒转一下。 */
   private static void tickRandomIdleLook(TamableFairyEntity fairy) {
      RandomSource random = fairy.getRandom();
      if (!fairy.hasIdleLookTarget() || fairy.tickCount >= fairy.getIdleLookNextChangeTick()) {
         float base = fairy.hasIdleLookTarget() ? fairy.getIdleLookTargetYaw() : fairy.getYRot();
         float targetYaw = base + (random.nextFloat() * 2.0F - 1.0F) * IDLE_RANDOM_YAW_SPAN;
         float targetPitch = (random.nextFloat() * 2.0F - 1.0F) * IDLE_RANDOM_PITCH_SPAN;
         fairy.setIdleLookTarget(targetYaw, targetPitch);
         fairy.setIdleLookNextChangeTick(fairy.tickCount + IDLE_LOOK_MIN_INTERVAL + random.nextInt(IDLE_LOOK_RANDOM_SPAN));
      }

      float targetYaw = fairy.getIdleLookTargetYaw();
      float yaw = fairy.getYRot();
      float nextYaw = yaw + Mth.clamp(Mth.wrapDegrees(targetYaw - yaw), -BODY_TURN_STEP, BODY_TURN_STEP);
      fairy.setYRot(nextYaw);
      fairy.yBodyRot = nextYaw;

      float headYaw = fairy.getYHeadRot();
      fairy.setYHeadRot(headYaw + Mth.clamp(Mth.wrapDegrees(targetYaw - headYaw), -HEAD_TURN_STEP, HEAD_TURN_STEP));

      float pitch = fairy.getXRot();
      float targetPitch = fairy.getIdleLookTargetPitch();
      fairy.setXRot(pitch + Mth.clamp(targetPitch - pitch, -PITCH_TURN_STEP, PITCH_TURN_STEP));
   }

   private static boolean landOnGround(TamableFairyEntity fairy) {
      double step = 0.2;
      AABB below = fairy.getBoundingBox().move(0.0, -step, 0.0);
      if (!fairy.level().noCollision(fairy, below)) {
         return true;
      } else {
         if (fairy.getY() > (double)fairy.level().getMinBuildHeight() + 1.0) {
            fairy.setPos(fairy.getX(), fairy.getY() - step, fairy.getZ());
         }

         fairy.setOnGround(false);
         return false;
      }
   }

   private static boolean shouldReturnToOwner(TamableFairyEntity fairy, Player owner) {
      double limit = FairyConfig.TELEPORT_DISTANCE.get();
      if (fairy.distanceToSqr(owner) <= limit * limit) return false;
      LivingEntity target = fairy.getTarget();
      if (!fairy.canEngage(target)) return true;
      double combatLimit = FairyAggro.returnDistance(limit, owner.distanceTo(target), FairyConfig.COMBAT_DISTANCE.get());
      return fairy.distanceToSqr(owner) > combatLimit * combatLimit;
   }

   /** 先手只看受威胁者自身的 10 格范围。实际受击、主人主动交战及已有目标仍走原有仇恨逻辑。 */
   @Nullable
   private static LivingEntity pickGuardThreat(TamableFairyEntity fairy, @Nullable Player owner) {
      if (owner != null && FairyHelper.isAttackableTarget(owner) && FairyAggro.inRange(fairy.distanceToSqr(owner))) {
         LivingEntity threat = pickThreatNear(fairy, owner, false);
         if (threat != null) return threat;
      }
      return pickThreatNear(fairy, fairy, false);
   }

   @Nullable
   private static LivingEntity pickThreatNear(TamableFairyEntity fairy, LivingEntity defended, boolean visibleOnly) {
      List<Mob> threats = fairy.level().getEntitiesOfClass(Mob.class, defended.getBoundingBox().inflate(GUARD_RANGE),
         mob -> mob != fairy && mob != defended && threatensNearby(mob, defended)
            && FairyAggro.inRange(fairy.distanceToSqr(mob)) && mob.canAttack(defended) && fairy.canAttack(mob)
            && !mob.isAlliedTo(defended) && !defended.isAlliedTo(mob) && !FairyConfig.isAutoAttackBlacklisted(mob.getType()));
      // 主人优先，同一受威胁者取最近的敌人。若换目标事件被取消，继续尝试下一个。
      if (threats.size() > 1) threats.sort(Comparator.comparingDouble(defended::distanceToSqr));
      for (Mob threat : threats) {
         if (visibleOnly && !fairy.hasLineOfSight(threat)) continue;
         if (fairy.respondToAttack(threat)) {
            fairy.getFairyState().getAggro().markGuardTarget(threat.getUUID());
            return threat;
         }
      }
      return null;
   }

   public static boolean canPreemptThreat(TamableFairyEntity fairy, LivingEntity target) {
      if (!fairy.isTame() || fairy.getFairyState().isAutoAttackEnabled() || !(target instanceof Mob mob)) return false;
      return threatensNearby(mob, fairy)
         || fairy.getOwner() instanceof Player owner && FairyHelper.isAttackableTarget(owner) && threatensNearby(mob, owner);
   }

   private static boolean threatensNearby(Mob mob, LivingEntity defended) {
      if (defended.distanceToSqr(mob) > GUARD_RANGE * GUARD_RANGE) return false;
      return attackTarget(mob) == defended;
   }

   @Nullable
   private static LivingEntity attackTarget(Mob mob) {
      LivingEntity target = mob.getTarget();
      if (target != null) return target;
      // 部分生物只通过 Brain 记录敌人。未注册该记忆的普通 Mob 不能直接调用 getMemory。
      var brain = mob.getBrain();
      return brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)
         ? brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null) : null;
   }

   public static boolean keepGuardTarget(TamableFairyEntity fairy, LivingEntity enemy) {
      LivingEntity owner = fairy.getOwner();
      LivingEntity victim = enemy instanceof Mob mob ? attackTarget(mob) : null;
      // 十格只限制发现目标。绕障时距离可能暂时变远，仍然锁定主人或自己的敌人继续追击。
      boolean threatening = victim == fairy || victim != null && victim == owner;
      boolean engaged = owner != null && (
         owner.getLastHurtMob() == enemy && FairyAggro.recentHit(owner.tickCount, owner.getLastHurtMobTimestamp())
         || owner.getLastHurtByMob() == enemy && FairyAggro.recentHit(owner.tickCount, owner.getLastHurtByMobTimestamp()));
      return fairy.getFairyState().getAggro().keepGuardTarget(enemy.getUUID(), threatening, engaged);
   }

   @Nullable
   private static LivingEntity assistOwner(TamableFairyEntity fairy, Player owner, @Nullable LivingEntity current) {
      FairyAggro aggro = fairy.getFairyState().getAggro();
      LivingEntity attacked = owner.getLastHurtMob();
      LivingEntity attacker = owner.getLastHurtByMob();
      int attackTick = owner.getLastHurtMobTimestamp();
      int hurtTick = owner.getLastHurtByMobTimestamp();
      // 先同时读完两条，再选更新的一条。同刻优先集火主人所选的敌人。
      // 有目标时只有新交战才抢占，空闲时仍可接手记忆期内的战斗。
      boolean attack = attacked != null && FairyAggro.recentHit(owner.tickCount, attackTick)
         && (aggro.observeOwnerHit(owner.getId(), attacked.getId(), attackTick, false) || current == null);
      boolean hurt = attacker != null && FairyAggro.recentHit(owner.tickCount, hurtTick)
         && (aggro.observeOwnerHit(owner.getId(), attacker.getId(), hurtTick, true) || current == null);
      if (hurt && (!attack || hurtTick > attackTick)) {
         if (fairy.respondToAttack(attacker)) return attacker;
         hurt = false;
      }
      if (attack && fairy.respondToAttack(attacked)) return attacked;
      if (hurt && fairy.respondToAttack(attacker)) return attacker;
      return current;
   }

   private static void tryCast(TamableFairyEntity fairy, FairyState state, ServerLevel level, @Nullable Player owner, @Nullable LivingEntity combatTarget) {
      if (!state.hasAnySpell()) {
         return;
      }

      long now = level.getGameTime();
      // 生命值低于 20% 时，不管下一次施法间隔有没有到，优先尝试「自愈」法术
      if (!(fairy instanceof SpecialFairyEntity) && fairy.getHealth() < fairy.getMaxHealth()
         && (double)FairyHelper.healthRatio(fairy) < LOW_HEALTH_SELF_HEAL_PRIORITY) {
         List<Integer> selfHealSlots = readySlots(state, now, FairyBehaviour.Kind.SELF_HEAL);
         if (!selfHealSlots.isEmpty() && castAny(fairy, state, selfHealSlots, fairy, now)) {
            return;
         }
      }

      if (now < state.getNextCastAt()) {
         return;
      }

      boolean inCombat = combatTarget != null && FairyHelper.isCombatAlive(combatTarget) && !FairyHelper.isAlly(fairy, combatTarget);
      double targetDistance = inCombat ? (double)fairy.distanceTo(combatTarget) : Double.MAX_VALUE;
      if (!trySupportCasts(fairy, state, owner, now, inCombat)) {
         if (inCombat && targetDistance <= COMBAT_RANGE) {
            if (castAny(fairy, state, readySlots(state, now, FairyBehaviour.Kind.COMBAT_SELF), fairy, now)) {
               return;
            }

            if (tryCombatCast(fairy, state, combatTarget, targetDistance, now)) {
               return;
            }
         }

         state.setNextCastAt(now + 20L);
      }
   }

   private static boolean tryCombatCast(TamableFairyEntity fairy, FairyState state, LivingEntity target, double distance, long now) {
      List<Integer> rangedSlots = readySlots(state, now, FairyBehaviour.Kind.COMBAT_RANGED);
      List<Integer> meleeSlots = readySlots(state, now, FairyBehaviour.Kind.COMBAT_MELEE);
      if (state.getStance(now) == 2) {
         meleeSlots.clear();
      }

      if (state.getStance(now) == 1 && !meleeSlots.isEmpty()) {
         if (dashOrCastMelee(fairy, state, target, distance, now, meleeSlots)) {
            return true;
         }

         state.setStance(0, 0L);
      }

      boolean rangedReady = !rangedSlots.isEmpty() && distance <= RANGED_CAST_RANGE && fairy.hasLineOfSight(target);
      if (!rangedReady && meleeSlots.isEmpty()) {
         return false;
      } else {
         boolean preferMelee;
         if (rangedReady && !meleeSlots.isEmpty()) {
            int lastStyle = state.getLastCombatStyle();
            if (lastStyle == 1) {
               preferMelee = true;
            } else if (lastStyle == 2) {
               preferMelee = false;
            } else {
               preferMelee = fairy.getRandom().nextBoolean();
            }
         } else {
            preferMelee = !meleeSlots.isEmpty();
         }

         if (preferMelee) {
            if (dashOrCastMelee(fairy, state, target, distance, now, meleeSlots)) {
               return true;
            }

            state.setStance(0, 0L);
         }

         if (rangedReady && castAny(fairy, state, rangedSlots, target, now)) {
            state.setLastCombatStyle(1);
            return true;
         } else {
            return !preferMelee && !meleeSlots.isEmpty() ? dashOrCastMelee(fairy, state, target, distance, now, meleeSlots) : false;
         }
      }
   }

   private static boolean dashOrCastMelee(TamableFairyEntity fairy, FairyState state, LivingEntity target, double distance, long now, List<Integer> meleeSlots) {
      if (distance <= 3.5 && fairy.hasLineOfSight(target)) {
         if (castAny(fairy, state, meleeSlots, target, now, true)) {
            state.setLastCombatStyle(2);
            return true;
         } else {
            return false;
         }
      } else {
         state.setStance(1, now + 80L);
         state.setLastCombatStyle(2);
         state.setNextCastAt(now + 5L);
         return true;
      }
   }

   private static void trySittingSupport(TamableFairyEntity fairy, FairyState state, Player owner, long now) {
      if (now >= state.getNextCastAt() && state.hasAnySpell()) {
         if (!trySupportCasts(fairy, state, owner, now, false)) {
            state.setNextCastAt(now + 20L);
         }
      }
   }

   private static boolean trySupportCasts(TamableFairyEntity fairy, FairyState state, @Nullable Player owner, long now, boolean inCombat) {
      // 下方两格法术槽里选了「自愈」模式的法术：自己的生命值未满时自动对自己使用
      if (trySelfHeal(fairy, state, now)) {
         return true;
      }

      List<Integer> allyHealSlots = readySlots(state, now, FairyBehaviour.Kind.ALLY_HEAL);
      if (!allyHealSlots.isEmpty()) {
         LivingEntity allyToHeal = findAllyToHeal(fairy, owner);
         if (allyToHeal != null && castAny(fairy, state, allyHealSlots, allyToHeal, now)) {
            return true;
         }
      }

      if (inCombat && owner != null && (double)fairy.distanceTo(owner) <= 24.0) {
         List<Integer> boostSlots = readySlots(state, now, FairyBehaviour.Kind.ALLY_BOOST);
         if (!boostSlots.isEmpty() && castAny(fairy, state, boostSlots, owner, now)) {
            return true;
         }
      }

      return false;
   }

   private static boolean trySelfHeal(TamableFairyEntity fairy, FairyState state, long now) {
      if (fairy.getHealth() < fairy.getMaxHealth()
         && (double)FairyHelper.healthRatio(fairy) < (Double)FairyConfig.SELF_HEAL_THRESHOLD.get()) {
         List<Integer> selfHealSlots = readySlots(state, now, FairyBehaviour.Kind.SELF_HEAL);
         return !selfHealSlots.isEmpty() && castAny(fairy, state, selfHealSlots, fairy, now);
      }

      return false;
   }

   private static List<Integer> readySlots(FairyState state, long now, FairyBehaviour.Kind kind) {
      List<Integer> slots = new ArrayList<>(6);

      for (int slot = 0; slot < state.getSpellSlotCount(); slot++) {
         if (state.isSpellReady(slot, now)) {
            FairySpellData data = FairySpellCaster.readScroll(state.getSpell(slot));
            if (data != null && !FairySpellCaster.isBlockedByActiveSummon(state, data)) {
               boolean support = !state.isCombatSlot(slot);
               int mode = state.getSlotMode(slot);

               boolean matches = switch (kind) {
                  case SELF_HEAL -> support && mode == FairyState.MODE_SELF_HEAL;
                  case ALLY_HEAL -> support && mode == FairyState.MODE_HEAL;
                  case ALLY_BOOST -> support && mode == FairyState.MODE_BOOST;
                  case COMBAT_RANGED -> !support && mode == FairyState.MODE_RANGED;
                  case COMBAT_MELEE -> !support && mode == FairyState.MODE_MELEE;
                  case COMBAT_SELF -> !support && mode == FairyState.MODE_SELF_BUFF;
               };
               if (matches) {
                  slots.add(slot);
               }
            }
         }
      }

      return slots;
   }

   private static boolean castAny(TamableFairyEntity fairy, FairyState state, List<Integer> slots, LivingEntity target, long now) {
      return castAny(fairy, state, slots, target, now, false);
   }

   private static boolean castAny(TamableFairyEntity fairy, FairyState state, List<Integer> slots, LivingEntity target, long now, boolean melee) {
      if (slots.isEmpty()) {
         return false;
      } else {
         Collections.shuffle(slots, new Random(fairy.getRandom().nextLong()));
         if (slots.size() > 1 && slots.get(0) == state.getLastCastSlot()) {
            slots.add(slots.remove(0));
         }

         for (int slot : slots) {
            FairySpellData data = FairySpellCaster.readScroll(state.getSpell(slot));
            if (castAt(fairy, state, slot, data, target, now, melee)) {
               return true;
            }
         }

         return false;
      }
   }

   private static boolean castAt(TamableFairyEntity fairy, FairyState state, int slot, FairySpellData data, LivingEntity target, long now, boolean melee) {
      if (data == null || fairy instanceof CirnoEntity cirno && data.getSpell() instanceof PerfectFreezeSpell freeze && !freeze.canCirnoCast(cirno, target)) {
         return false;
      } else {
         FairySpellCaster.CastOutcome outcome = FairySpellCaster.cast(fairy, state, slot, data, target, melee);
         if (outcome == FairySpellCaster.CastOutcome.FAILED) {
            state.setSpellCooldown(slot, now + 40L, 40L);
            return false;
         } else {
            state.setLastCastSlot(slot);
            if (outcome == FairySpellCaster.CastOutcome.COMPLETED) {
               long cooldown = FairySpellCaster.cooldownTicks(fairy, data);
               state.setSpellCooldown(slot, now + cooldown, cooldown);
               state.setNextCastAt(now + fairy.getSpellCastIntervalTicks());
               if (melee) {
                  state.setStance(2, now + 40L);
               }
            } else if (outcome == FairySpellCaster.CastOutcome.MULTI_STARTED) {
               state.setNextCastAt(now + fairy.getSpellCastIntervalTicks());
               if (melee) {
                  state.setStance(2, now + 40L);
               }
            }

            return true;
         }
      }
   }

   public static void onCastFinished(TamableFairyEntity fairy, FairyState state, long now, boolean melee) {
      state.setNextCastAt(now + fairy.getSpellCastIntervalTicks());
      if (melee) {
         state.setStance(2, now + 40L);
      }
   }

   @Nullable
   private static LivingEntity findAllyToHeal(TamableFairyEntity fairy, @Nullable Player owner) {
      double threshold = (Double)FairyConfig.ALLY_HEAL_THRESHOLD.get();
      if (owner != null && (double)fairy.distanceTo(owner) <= 24.0 && (double)FairyHelper.healthRatio(owner) < threshold) {
         return owner;
      } else {
         UUID ownerId = fairy.getOwnerUUID();
         if (ownerId == null) {
            return null;
         } else {
            for (EntityMaid maid : fairy.level().getEntitiesOfClass(EntityMaid.class, fairy.getBoundingBox().inflate(24.0))) {
               if (FairyHelper.isCombatAlive(maid) && ownerId.equals(maid.getOwnerUUID()) && (double)FairyHelper.healthRatio(maid) < threshold) {
                  return maid;
               }
            }

            for (TamableFairyEntity other : fairy.level().getEntitiesOfClass(TamableFairyEntity.class, fairy.getBoundingBox().inflate(24.0))) {
               if (other != fairy
                  && FairyHelper.isCombatAlive(other)
                  && other.isTame()
                  && ownerId.equals(other.getOwnerUUID())
                  && (double)FairyHelper.healthRatio(other) < threshold) {
                  return other;
               }
            }

            return null;
         }
      }
   }

   private static enum Kind {
      SELF_HEAL,
      ALLY_HEAL,
      ALLY_BOOST,
      COMBAT_RANGED,
      COMBAT_MELEE,
      COMBAT_SELF;
   }
}
