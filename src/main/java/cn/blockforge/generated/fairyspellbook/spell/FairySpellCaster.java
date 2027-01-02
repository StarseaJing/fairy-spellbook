package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.event.FairyBehaviour;
import io.redspace.ironsspellbooks.registries.AttributeRegistry;
import io.redspace.ironsspellbooks.registries.SpellRegistry;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.cast.CastType;
import io.redspace.ironsspellbooks.util.Utils;
import io.redspace.skillcasting.summon.SummonManager;
import io.redspace.skillcasting.event.SummonEvent;
import io.redspace.skillcasting.animation.AnimationHolder;
import io.redspace.skillcasting.cast.ActiveCast;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.CastEndReason;
import io.redspace.skillcasting.cast.EntityCasterRef;
import io.redspace.skillcasting.cast.SkillcastingManager;
import io.redspace.skillcasting.component.TargetedEntitiesData;
import io.redspace.skillcasting.network.SkillcastingNetwork;
import io.redspace.skillcasting.registry.SkillcastingAttributes;
import io.redspace.skillcasting.registry.SkillcastingComponentTypes;
import io.redspace.skillcasting.recast.RecastConfig;
import io.redspace.skillcasting.summon.SummonedEntitiesCastData;
import io.redspace.skillcasting.resolver.CasterDirectionResolver;
import io.redspace.skillcasting.resolver.MobAimDirectionResolver;
import io.redspace.skillcasting.summon.SummonHelper;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FairySpellCaster {
   private static final ResourceLocation SPELL_POWER_ID = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "fairy_spell_power");
   /** 近战槽位的法术不再跳过吟唱，统一吟唱 0.25 秒（5 tick）。 */
   private static final int MELEE_CAST_TIME_TICKS = 5;
   private static final int MULTI_CAST_SEGMENT_INTERVAL_TICKS = 11;
   private static final double MULTI_MELEE_CAST_RANGE = 3.5;
   private static final int TARGET_LOST_GRACE_TICKS = 10;
   private static final int SUMMON_RECALL_OUT_OF_COMBAT_TICKS = 200;

   private FairySpellCaster() {
   }

   @Nullable
   public static FairySpellData readScroll(ItemStack stack) {
      FairySpellData data = stack == null ? null : FairyScrolls.read(stack);
      return data != null && !FairyConfig.isBlacklisted(data.getSpell().getSkillId().toString()) ? data : null;
   }

   public static void syncSpellPowerMultiplier(TamableFairyEntity fairy, FairyState state) {
      double multiplier = (Double)FairyConfig.SPELL_POWER_MULTIPLIER.get();
      AttributeInstance instance = fairy.getAttribute(AttributeRegistry.SPELL_POWER);
      if (instance != null) {
         boolean hasModifier = instance.getModifier(SPELL_POWER_ID) != null;
         if (Math.abs(multiplier - 1.0) < 1.0E-4) {
            if (hasModifier) {
               instance.removeModifier(SPELL_POWER_ID);
            }

            state.setLastAppliedPowerMultiplier(1.0);
         } else if (!hasModifier || !(Math.abs(state.getLastAppliedPowerMultiplier() - multiplier) < 1.0E-4)) {
            instance.removeModifier(SPELL_POWER_ID);
            instance.addTransientModifier(new AttributeModifier(SPELL_POWER_ID, multiplier - 1.0, Operation.ADD_MULTIPLIED_TOTAL));
            state.setLastAppliedPowerMultiplier(multiplier);
         }
      }
   }

   public static CastOutcome cast(TamableFairyEntity fairy, FairyState state, int slot, FairySpellData data, @Nullable LivingEntity target, boolean melee) {
      if (!(fairy.level() instanceof ServerLevel level) || !FairyHelper.isCombatAlive(fairy) || data == null
         || state.isContinuousCasting() || state.isMultiCasting()) {
         return CastOutcome.FAILED;
      }
      // 辅助槽的“增益”和战斗槽的“近战”编号相同，必须同时判断槽位。
      melee = slot >= 0 && state.isCombatSlot(slot) && state.getSlotMode(slot) == FairyState.MODE_MELEE;
      return startCast(fairy, state, level, slot, data, target, melee, null);
   }

   /** 首段和重施都走相同的预检与吟唱。重施等待期间只保留多段会话，吟唱时由计时会话接管。 */
   private static CastOutcome startCast(TamableFairyEntity fairy, FairyState state, ServerLevel level, int slot, FairySpellData data,
      @Nullable LivingEntity target, boolean melee, @Nullable FairyState.MultiCastSession recast) {
      AbstractSpell spell = data.getSpell();
      if (spell == null || FairyConfig.isBlacklisted(spell.getSkillId().toString())) {
         return CastOutcome.FAILED;
      }
      int rank = Math.max(1, data.getLevel());
      CastContext context = null;
      try {
         if (target != null) faceTarget(fairy, target);
         context = buildContext(fairy, spell, rank, target);
         if (!spell.isEnabled() || !spell.checkPreCastConditions(context)) return CastOutcome.FAILED;
         int duration = castDuration(fairy, state, slot, context, melee, recast);
         context.set(SkillcastingComponentTypes.CAST_TIME, duration);
         state.setCastContext(context);
         spell.onServerCastStart(context);
         showCastAnimation(fairy, context.getOrNull(SkillcastingComponentTypes.CAST_START_ANIMATION), duration > 0);
         UUID targetId = target == null ? null : target.getUUID();
         if (duration > 0) {
            var session = new FairyState.ContinuousCastSession(slot, data, targetId, melee);
            session.setRemainingCastTicks(duration);
            // The fairy owns server-side casting. Skillcasting drives the original client effects.
            SkillcastingNetwork.syncCastStart(context.caster(), new ActiveCast(context, level.getGameTime()));
            state.setContinuousCast(session);
            return CastOutcome.CONTINUOUS_STARTED;
         }
         return release(fairy, state, slot, data, targetId, melee, recast);
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to start fairy spell {}", spell.getSkillId(), error);
         if (state.getCastContext() != null) complete(fairy, data, true);
         return CastOutcome.FAILED;
      } finally {
         if (!state.isContinuousCasting()) state.setCastContext(null);
      }
   }

   private static CastContext buildContext(TamableFairyEntity fairy, AbstractSpell spell, int rank, @Nullable LivingEntity target) {
      CastContext context = SkillcastingManager.buildCastContext(new EntityCasterRef(fairy), spell.holder(), rank, CastSource.EMPTY);
      spell.setupAIContext(context, fairy);
      setupTargetData(fairy, spell, target, context);
      resetMobAim(fairy, target, context);
      return context;
   }

   private static int castDuration(TamableFairyEntity fairy, FairyState state, int slot, CastContext context,
      boolean melee, @Nullable FairyState.MultiCastSession recast) {
      CastType type = context.skill().value().getCastType();
      int duration = context.getOrDefault(SkillcastingComponentTypes.CAST_TIME, 0);
      if (type == CastType.CONTINUOUS) return Math.max(1, duration);
      if (slot >= 0 && fairy.skipsSpellChant(state.isCombatSlot(slot), state.getSlotMode(slot))) return 0;
      duration = melee ? MELEE_CAST_TIME_TICKS : type == CastType.LONG ? Math.max(0, duration) : 0;
      return recast == null ? duration : Math.min(duration, recast.getSegmentIntervalTicks());
   }

   public static void syncCastToTrackingPlayer(TamableFairyEntity fairy, ServerPlayer player) {
      FairyState state = fairy.getFairyState();
      var session = state.getContinuousCast();
      CastContext context = state.getCastContext();
      if (session == null || context == null) return;

      int elapsed = context.getOrDefault(SkillcastingComponentTypes.CAST_TIME, 0) - session.getRemainingCastTicks();
      long startedAt = fairy.level().getGameTime() - elapsed;
      SkillcastingNetwork.syncCastStart(player, context.caster(), new ActiveCast(context, startedAt));
   }

   private static void complete(TamableFairyEntity fairy, FairySpellData data, boolean cancelled) {
      AbstractSpell spell = data.getSpell();
      CastContext context = fairy.getFairyState().getCastContext();
      if (context != null) {
         CastEndReason reason = cancelled ? CastEndReason.INTERRUPTED : CastEndReason.COMPLETED;
         try {
            spell.onServerCastComplete(context, reason);
         } catch (Exception error) {
            FairySpellbook.LOGGER.debug("Failed to finish fairy spell {}", spell.getSkillId(), error);
         } finally {
            discardPendingTargetArea(context);
            if (context.getOrDefault(SkillcastingComponentTypes.CAST_TIME, 0) > 0) {
               SkillcastingNetwork.syncCastEnd(context.caster(), context, reason);
            }
         }
      }
      if (cancelled) {
         fairy.stopCastAnimation();
      } else if (context != null) {
         var animation = context.getOrNull(SkillcastingComponentTypes.CAST_FINISH_ANIMATION);
         if (animation == null || animation.getType() == AnimationHolder.Type.PASS) {
            fairy.finishCastAnimation();
         } else {
            showCastAnimation(fairy, animation, false);
         }
      }
   }

   private static void showCastAnimation(TamableFairyEntity fairy, @Nullable AnimationHolder animation, boolean timed) {
      if (animation == null || animation.getType() == AnimationHolder.Type.PASS) return;

      var clip = animation.getAnimation();
      var file = animation.getGeoFileResource();
      if (animation.getType() == AnimationHolder.Type.ANIMATION && clip.isPresent() && file.isPresent()) {
         fairy.showCastClip(clip.get(), file.get(), timed);
      } else {
         fairy.stopCastAnimation();
      }
   }

   private static CastOutcome release(TamableFairyEntity fairy, FairyState state, int slot, FairySpellData data,
      @Nullable UUID targetId, boolean melee, @Nullable FairyState.MultiCastSession recast) {
      AbstractSpell spell = data.getSpell();
      int rank = Math.max(1, data.getLevel());
      int segments;
      int segmentIntervalTicks;
      if (recast == null) {
         int[] custom = fairy.getCustomMultiCastConfig(spell.getSkillId().toString(), rank);
         if (custom != null && custom.length >= 3) {
            int minSegments = Math.max(1, Math.min(custom[0], custom[1]));
            int maxSegments = Math.max(minSegments, custom[1]);
            segments = minSegments + fairy.getRandom().nextInt(maxSegments - minSegments + 1);
            segmentIntervalTicks = Math.max(1, custom[2]);
         } else {
            segments = state.getCastContext().find(SkillcastingComponentTypes.RECAST_CONFIG)
               .map(RecastConfig::totalCasts).orElse(1);
            segmentIntervalTicks = MULTI_CAST_SEGMENT_INTERVAL_TICKS;
         }
      } else {
         segments = recast.getRemainingSegments();
         segmentIntervalTicks = Math.max(1, recast.getSegmentIntervalTicks());
      }
      castSpell(fairy, state, slot, spell, targetId);
      Set<UUID> summons = state.getCastContext().find(SkillcastingComponentTypes.SUMMONED_ENTITY_DATA)
         .map(SummonedEntitiesCastData::getSummons).map(Set::copyOf).orElseGet(Set::of);
      complete(fairy, data, false);
      if (fairy instanceof YoruEntity yoru && YoruEntity.BLOOD_STEP.equals(spell.getSkillId().toString())
         && fairy.level() instanceof ServerLevel level) {
         castYoruAcupuncture(yoru, level, resolveTarget(level, targetId));
      }
      long now = fairy.level().getGameTime();
      if (isSummonSpell(spell, summons)) {
         state.setSummonSession(new FairyState.SummonSession(slot, data, summons));
         state.setLastCombatTick(now);
      } else if (segments > 1) {
         state.setMultiCast(new FairyState.MultiCastSession(slot, data, targetId, melee, segments - 1,
            now + segmentIntervalTicks, segmentIntervalTicks));
         if (melee) state.setStance(FairyState.STANCE_RETREAT, now + 40L);
         return CastOutcome.MULTI_STARTED;
      }
      if (recast != null) finishMultiCast(fairy, state, now, false);
      return CastOutcome.COMPLETED;
   }

   private static void castYoruAcupuncture(YoruEntity yoru, ServerLevel level, @Nullable LivingEntity target) {
      if (!isOffensiveCastTarget(yoru, target)
         || FairyConfig.isBlacklisted(YoruEntity.ACUPUNCTURE)) {
         return;
      }

      AbstractSpell spell = SpellRegistry.getSpell(ResourceLocation.parse(YoruEntity.ACUPUNCTURE));
      if (spell == null) {
         return;
      }

      try {
         faceTarget(yoru, target);
         CastContext context = buildContext(yoru, spell, spell.getMaxLevel(), target);
         context.set(SkillcastingComponentTypes.CAST_TIME, 0);
         if (spell.checkPreCastConditions(context)) {
            spell.onServerCastStart(context);
            spell.onCast(level, context);
            spell.onPostCast(context);
            spell.onServerCastComplete(context, CastEndReason.COMPLETED);
         }
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to cast Yoru's Acupuncture follow-up", error);
      }
   }

   public static void tickContinuousCast(TamableFairyEntity fairy, FairyState state, ServerLevel level) {
      FairyState.ContinuousCastSession session = state.getContinuousCast();
      if (session == null) return;
      long now = level.getGameTime();
      FairySpellData data = session.getSpellData();
      AbstractSpell spell = data.getSpell();
      CastContext context = state.getCastContext();
      if (!FairyHelper.isCombatAlive(fairy) || context == null || state.getSpell(session.getSlot()).isEmpty()) {
         interruptContinuousCast(fairy, state, now);
         return;
      }
      LivingEntity target = resolveTarget(level, session.getTargetUuid());
      boolean retargeted = false;
      if (session.getTargetUuid() != null && !isValidSessionTarget(fairy, state, session.getSlot(), target)) {
         // 锁定目标的吟唱，以及治疗、增益法术，不能把原有目标数据转给敌人。
         if (spell.getCastType() == CastType.LONG || session.isMelee() || !state.isCombatSlot(session.getSlot())
            || state.getSlotMode(session.getSlot()) == FairyState.MODE_SELF_BUFF) {
            interruptContinuousCast(fairy, state, now);
            return;
         }
         target = findReplacementTarget(fairy);
         if (target == null) {
            if (session.getTargetLostAt() < 0) session.setTargetLostAt(now);
            if (now - session.getTargetLostAt() >= TARGET_LOST_GRACE_TICKS) interruptContinuousCast(fairy, state, now);
            return;
         }
         session.setTargetUuid(target.getUUID());
         retargeted = true;
      }
      session.setTargetLostAt(-1L);
      if (target != null) faceTarget(fairy, target);
      try {
         // 在法术本次 tick 读取目标前同步转火，保留法术自管的附加数据。
         if (retargeted) {
            setupTargetData(fairy, spell, target, context);
            resetMobAim(fairy, target, context);
         }
         int remaining = session.advanceCastTick();
         context.find(SkillcastingComponentTypes.DIRECTION_RESOLVER).ifPresent(resolver -> resolver.onServerCastTick(context));
         spell.onServerCastTick(context);
         if (state.getContinuousCast() != session) return;
         if (remaining <= 0) {
            finishContinuousCast(fairy, state, now, false);
            return;
         }
         if (spell.getCastType() == CastType.CONTINUOUS && (remaining + 1) % Math.max(1, spell.continuousInterval()) == 0) {
            if (!retargeted) setupTargetData(fairy, spell, target, context);
            castSpell(fairy, state, session.getSlot(), spell, session.getTargetUuid());
         }
         if (state.getContinuousCast() == session) {
            SkillcastingNetwork.syncDirtyCastComponents(context.caster(), context);
         }
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Fairy cast tick failed for {}", spell.getSkillId().toString(), error);
         interruptContinuousCast(fairy, state, now);
      }
   }

   private static void castSpell(TamableFairyEntity fairy, FairyState state, int slot, AbstractSpell spell, @Nullable UUID targetId) {
      CirnoEntity attacker = null;
      if (!(spell instanceof PerfectFreezeSpell) && fairy instanceof CirnoEntity cirno
         && fairy.level() instanceof ServerLevel level && targetId != null && state.isCombatSlot(slot)) {
         int mode = state.getSlotMode(slot);
         if (mode == FairyState.MODE_RANGED || mode == FairyState.MODE_MELEE) {
            LivingEntity target = resolveTarget(level, targetId);
            if (isOffensiveCastTarget(fairy, target)) {
               attacker = cirno;
            }
         }
      }
      if (fairy.level() instanceof ServerLevel castLevel && state.getCastContext() != null) {
         CastContext context = state.getCastContext();
         spell.onCast(castLevel, context);
         spell.onPostCast(context);
      }
      if (attacker != null) {
         attacker.playSpellAttackVoice();
      }
   }

   public static void interruptContinuousCast(TamableFairyEntity fairy, FairyState state, long now) {
      if (!state.isContinuousCasting()) {
         discardPendingTargetArea(state.getCastContext());
      } else {
         finishContinuousCast(fairy, state, now, true);
      }
   }

   public static void tickMultiCast(TamableFairyEntity fairy, FairyState state, ServerLevel level) {
      // 重施吟唱期间保留剩余段数，但只推进计时，不能再次启动同一段。
      if (state.isContinuousCasting()) {
         tickContinuousCast(fairy, state, level);
         return;
      }
      FairyState.MultiCastSession session = state.getMultiCast();
      if (session == null) return;
      long now = level.getGameTime();
      int slot = session.getSlot();
      if (!FairyHelper.isCombatAlive(fairy) || state.getSpell(slot).isEmpty()) {
         finishMultiCast(fairy, state, now, true);
         return;
      }
      LivingEntity target = resolveTarget(level, session.getTargetUuid());
      if (session.getTargetUuid() != null && !isValidSessionTarget(fairy, state, slot, target)) {
         if (!state.isCombatSlot(slot) || state.getSlotMode(slot) == FairyState.MODE_SELF_BUFF) {
            finishMultiCast(fairy, state, now, true);
            return;
         }
         target = findReplacementTarget(fairy);
         if (target == null) {
            if (session.getTargetLostAt() < 0) session.setTargetLostAt(now);
            if (now - session.getTargetLostAt() >= TARGET_LOST_GRACE_TICKS) finishMultiCast(fairy, state, now, true);
            return;
         }
         session.setTargetUuid(target.getUUID());
      }
      session.setTargetLostAt(-1L);
      if (target != null) faceTarget(fairy, target);
      FairySpellData data = session.getSpellData();
      AbstractSpell spell = data.getSpell();
      int chant = spell.getCastType() == CastType.CONTINUOUS ? 0
         : castDuration(fairy, state, slot, buildContext(fairy, spell, data.getLevel(), target), session.isMelee(), session);
      long nextStart = session.getNextSegmentAt() - chant;
      if (session.isMelee() && (now < nextStart || target != null
         && (fairy.distanceTo(target) > MULTI_MELEE_CAST_RANGE || !fairy.hasLineOfSight(target)))) {
         if (state.getStance(now) == FairyState.STANCE_ORBIT || now >= nextStart) {
            state.setStance(FairyState.STANCE_DASH, now + 80L);
         }
         return;
      }
      if (now < nextStart) return;
      if (startCast(fairy, state, level, slot, data, target, session.isMelee(), session) == CastOutcome.FAILED) {
         finishMultiCast(fairy, state, now, true);
      }
   }

   public static void interruptMultiCast(TamableFairyEntity fairy, FairyState state, long now) {
      if (!state.isMultiCasting()) return;
      if (state.isContinuousCasting()) interruptContinuousCast(fairy, state, now);
      else finishMultiCast(fairy, state, now, true);
   }

   private static void finishMultiCast(TamableFairyEntity fairy, FairyState state, long now, boolean cancelled) {
      FairyState.MultiCastSession session = state.getMultiCast();
      if (session == null) return;
      state.setMultiCast(null);
      FairySpellData data = session.getSpellData();
      if (cancelled) fairy.stopCastAnimation();
      long cooldown = cooldownTicks(fairy, data);
      state.setSpellCooldown(session.getSlot(), now + cooldown, cooldown);
      FairyBehaviour.onCastFinished(fairy, state, now, !cancelled && session.isMelee());
   }

   private static void finishContinuousCast(TamableFairyEntity fairy, FairyState state, long now, boolean cancelled) {
      FairyState.ContinuousCastSession session = state.getContinuousCast();
      if (session == null) return;
      state.setContinuousCast(null);
      FairySpellData data = session.getSpellData();
      FairyState.MultiCastSession recast = state.getMultiCast();
      try {
         // 只有 LONG 和「近战吟唱延迟」在计时结束时才真正释放一次；持续施法在计时中已经逐次 onCast。
         boolean delayedRelease = data.getSpell().getCastType() == CastType.LONG
            || (session.isMelee() && data.getSpell().getCastType() != CastType.CONTINUOUS);
         if (!cancelled && delayedRelease) {
            CastOutcome result = release(fairy, state, session.getSlot(), data, session.getTargetUuid(), session.isMelee(), recast);
            // 连段只在最后一段进入冷却，由 finishMultiCast 结算。
            if (result == CastOutcome.MULTI_STARTED || recast != null) return;
         } else {
            complete(fairy, data, cancelled);
         }
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to release fairy spell {}", data.getSpell().getSkillId().toString(), error);
         cancelled = true;
         complete(fairy, data, true);
      } finally {
         discardPendingTargetArea(state.getCastContext());
         state.setCastContext(null);
      }
      if (recast != null) {
         finishMultiCast(fairy, state, now, cancelled);
      } else {
         long cooldown = cooldownTicks(fairy, data);
         state.setSpellCooldown(session.getSlot(), now + cooldown, cooldown);
         FairyBehaviour.onCastFinished(fairy, state, now, !cancelled && session.isMelee());
      }
   }

   /** 行为 tick 已先处理反击历史、主人近期交战和主动开关。连发不能自行扩大索敌范围。 */
   @Nullable
   private static LivingEntity findReplacementTarget(TamableFairyEntity fairy) {
      LivingEntity current = fairy.getTarget();
      return isOffensiveCastTarget(fairy, current) ? current : null;
   }

   private static boolean isValidSessionTarget(TamableFairyEntity fairy, FairyState state, int slot, @Nullable LivingEntity target) {
      if (state.isCombatSlot(slot) && state.getSlotMode(slot) != FairyState.MODE_SELF_BUFF) {
         // 仇恨转移时旧目标可能仍活着，攻击法术只能接续当前战斗目标。
         return target == fairy.getTarget() && isOffensiveCastTarget(fairy, target);
      }
      return FairyHelper.isCombatAlive(target) && FairyHelper.isAlly(fairy, target)
         && fairy.distanceToSqr(target) <= FairyBehaviour.COMBAT_RANGE * FairyBehaviour.COMBAT_RANGE;
   }

   private static boolean isOffensiveCastTarget(TamableFairyEntity fairy, @Nullable LivingEntity target) {
      return fairy.canEngage(target) && fairy.distanceToSqr(target) <= FairyBehaviour.COMBAT_RANGE * FairyBehaviour.COMBAT_RANGE;
   }

   private static boolean isSummonSpell(AbstractSpell spell, Set<UUID> newSummons) {
      String path = spell.getSkillId().getPath();
      return !newSummons.isEmpty() || spell instanceof FairyFeastSpell || spell instanceof IceFairySpell
         || path.contains("summon") || path.equals("raise_dead");
   }

   public static boolean isBlockedByActiveSummon(FairyState state, @Nullable FairySpellData data) {
      FairyState.SummonSession session = state == null ? null : state.getSummonSession();
      var active = session == null ? null : session.getSpellData();
      return data != null && active != null && active.getSpell() == data.getSpell();
   }

   private static boolean hasLivingSummon(FairyState.SummonSession session, ServerLevel level) {
      for (UUID uuid : session.getSummons()) {
         Entity entity = level.getEntity(uuid);
         if (entity != null && entity.isAlive()) return true;
      }
      return false;
   }

   public static void tickSummonSession(TamableFairyEntity fairy, FairyState state, ServerLevel level, long now) {
      FairyState.SummonSession session = state.getSummonSession();
      if (session == null) {
         // The fallback lookup scans loaded entities. Ordinary casts already record their summons in the context.
         if ((fairy.tickCount + fairy.getId()) % 20 != 0) return;
         session = adoptSummons(fairy, state, level, now);
         if (session == null) {
            return;
         }
      }

      if (!hasLivingSummon(session, level)) {
         state.setSummonSession(null);
         return;
      }

      // 自己在这里判断交战状态，不再完全依赖外部写入的 lastCombatTick：
      // 只要还有活着的、非友方的目标就继续算交战，脱战计时才不会莫名被刷新或永远不走。
      if (isFighting(fairy)) {
         state.setLastCombatTick(now);
      }

      if (!FairyHelper.isCombatAlive(fairy) || now - state.getLastCombatTick() >= (long)SUMMON_RECALL_OUT_OF_COMBAT_TICKS) {
         recallSummons(fairy, state, level, now);
      }
   }

   /**
    * 兜底：妖精名下还有活着的召唤物、却没有召唤会话时（比如存档重载、施法被打断等把会话弄丢了），
    * 重新把它们接管下来，保证脱战 10 秒照常收回。
    */
   @Nullable
   private static FairyState.SummonSession adoptSummons(TamableFairyEntity fairy, FairyState state, ServerLevel level, long now) {
      Set<UUID> tracked = summonIds(fairy);
      if (tracked.isEmpty()) {
         return null;
      }

      Set<UUID> alive = new HashSet<>();
      for (UUID uuid : tracked) {
         Entity entity = level.getEntity(uuid);
         if (entity != null && !entity.isRemoved()) {
            alive.add(uuid);
         }
      }

      if (alive.isEmpty()) {
         return null;
      }

      int slot = -1;
      FairySpellData data = null;
      for (int i = 0; i < state.getSpellSlotCount(); i++) {
         FairySpellData candidate = readScroll(state.getSpell(i));
         if (candidate != null && candidate.getSpell() != null && isSummonSpell(candidate.getSpell(), Set.of())) {
            slot = i;
            data = candidate;
            break;
         }
      }

      FairyState.SummonSession session = new FairyState.SummonSession(slot, data, alive);
      state.setSummonSession(session);
      state.setLastCombatTick(now);
      return session;
   }

   /** 妖精自己是否还在交战：有活着的、非友方的目标。自己的召唤物在 FairyHelper.isAlly 里已经算友方，不会被算进交战。 */
   private static boolean isFighting(TamableFairyEntity fairy) {
      return fairy.canEngage(fairy.getTarget());
   }

   public static void recallSummons(TamableFairyEntity fairy, FairyState state, ServerLevel level, long now) {
      // 即使还没有记录到召唤会话，也要把 SummonManager 里属于这只妖精的召唤物一起收回来。
      Set<UUID> uuids = new HashSet<>(summonIds(fairy));
      FairyState.SummonSession session = state.getSummonSession();
      if (session != null) {
         uuids.addAll(session.getSummons());
      }

      for (UUID uuid : uuids) {
         Entity entity = level.getEntity(uuid);
         if (entity != null && !entity.isRemoved()) {
            if (SummonHelper.isSummon(entity)) {
               SummonManager.unsummon(entity, SummonEvent.Ended.Reason.DISMISSED);
            } else {
               entity.discard();
            }
         }
      }

      state.setSummonSession(null);
      state.setLastCombatTick(now);
   }

   public static long cooldownTicks(TamableFairyEntity fairy, FairySpellData data) {
      if (data != null && data.getSpell() != null) {
         int base;
         try {
            var context = fairy.getFairyState().getCastContext();
            if (context == null || context.skill().value() != data.getSpell()) {
               context = SkillcastingManager.buildCastContext(
                  new EntityCasterRef(fairy), data.getSpell().holder(), data.getLevel(), CastSource.EMPTY);
            }
            base = context.getOrDefault(SkillcastingComponentTypes.COOLDOWN_TICKS, 0);
         } catch (Exception var7) {
            FairySpellbook.LOGGER.debug("Failed to query base cooldown for spell", var7);
            base = 0;
         }

         double multiplier = (Double)FairyConfig.COOLDOWN_MULTIPLIER.get();
         double cdrFactor = cooldownFactor(fairy);
         return Math.max(0L, Math.round((double)base * multiplier * fairy.getSpellCooldownMultiplier() * cdrFactor));
      } else {
         return 0L;
      }
   }

   public static double cooldownFactor(TamableFairyEntity fairy) {
      if (fairy == null) {
         return 1.0;
      } else {
         try {
            double cdrAttr = fairy.getAttributeValue(SkillcastingAttributes.COOLDOWN_REDUCTION);
            return Math.max(0.1, 2.0 - Utils.softCapFormula(cdrAttr));
         } catch (Exception var3) {
            FairySpellbook.LOGGER.debug("Failed to compute cooldown factor for {}", fairy.getUUID(), var3);
            return 1.0;
         }
      }
   }

   private static void resetMobAim(TamableFairyEntity fairy, @Nullable LivingEntity target, CastContext context) {
      if (target == fairy || !FairyHelper.isCombatAlive(target)) return;
      var resolver = context.getOrNull(SkillcastingComponentTypes.DIRECTION_RESOLVER);
      if (resolver instanceof CasterDirectionResolver || resolver instanceof MobAimDirectionResolver) {
         context.set(SkillcastingComponentTypes.DIRECTION_RESOLVER, new MobAimDirectionResolver(target));
      }
   }

   private static void setupTargetData(TamableFairyEntity fairy, AbstractSpell spell, @Nullable LivingEntity target, CastContext context) {
      if (target == null || !FairyHelper.isCombatAlive(target)) return;
      context.set(SkillcastingComponentTypes.TARGETED_ENTITIES, new TargetedEntitiesData(target));
      String id = spell.getSkillId().toString();
      if (id.equals("irons_spellbooks:teleport") || id.endsWith("_step")) {
         Vec3 candidate = target.position().subtract(target.getLookAngle().multiply(3, 0, 3));
         candidate = Utils.moveToRelativeGroundLevel(fairy.level(), candidate, 5);
         if (fairy.level().noCollision(fairy, fairy.getBoundingBox().move(candidate.subtract(fairy.position())))) {
            context.set(SkillcastingComponentTypes.TARGET_POSITION, candidate);
         }
      } else if (id.equals("irons_spellbooks:starfall") || id.equals("irons_spellbooks:scorch")) {
         context.set(SkillcastingComponentTypes.TARGET_POSITION, Utils.moveToRelativeGroundLevel(fairy.level(), target.position(), 12));
      }
   }

   private static void discardPendingTargetArea(@Nullable CastContext context) {
      if (context != null && context.level() instanceof ServerLevel level) {
         var attached = context.remove(SkillcastingComponentTypes.ATTACHED_ENTITIES);
         if (attached != null) {
            for (UUID id : attached.getTargets()) {
               if (level.getEntity(id) instanceof io.redspace.ironsspellbooks.entity.spells.target_area.TargetedAreaEntity area) area.discard();
            }
         }
      }
   }

   private static Set<UUID> summonIds(TamableFairyEntity fairy) {
      Set<UUID> ids = new HashSet<>();
      if (fairy.level() instanceof ServerLevel level) {
         for (Entity entity : SummonHelper.getSummons(level.getServer(), new EntityCasterRef(fairy).id())) {
            ids.add(entity.getUUID());
         }
      }
      return ids;
   }

   @Nullable
   private static LivingEntity resolveTarget(ServerLevel level, @Nullable UUID uuid) {
      if (uuid == null) {
         return null;
      } else {
         return level.getEntity(uuid) instanceof LivingEntity living ? living : null;
      }
   }

   private static void faceTarget(TamableFairyEntity fairy, LivingEntity target) {
      double dx = target.getX() - fairy.getX();
      double dz = target.getZ() - fairy.getZ();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (!(horizontal < 1.0E-6)) {
         float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
         double dy = target.getEyeY() - fairy.getEyeY();
         float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
         fairy.setYRot(yaw);
         fairy.setYHeadRot(yaw);
         fairy.yRotO = yaw;
         fairy.setXRot(pitch);
         fairy.xRotO = pitch;
         if (fairy.getLookControl() != null) {
            fairy.getLookControl().setLookAt(target, 30.0F, 30.0F);
         }
      }
   }

   public static enum CastOutcome {
      FAILED,
      COMPLETED,
      CONTINUOUS_STARTED,
      MULTI_STARTED;
   }
}
