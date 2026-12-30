package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.event.FairyBehaviour;
import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastData;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.capabilities.magic.SyncedSpellData;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import io.redspace.ironsspellbooks.entity.spells.target_area.TargetedAreaEntity;
import io.redspace.ironsspellbooks.spells.TargetAreaCastData;
import io.redspace.ironsspellbooks.spells.ender.StarfallSpell.StarfallCastData;
import io.redspace.ironsspellbooks.spells.ender.TeleportSpell.TeleportData;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FairySpellCaster {
   private static final UUID SPELL_POWER_UUID = UUID.fromString("1c9f0d1e-8a2b-4c3d-9e5f-6a7b8c9d0e1f");
   private static final int CONTINUOUS_CAST_TICK_INTERVAL = 10;
   /** 近战槽位的法术不再跳过吟唱，统一吟唱 0.25 秒（5 tick）。 */
   private static final int MELEE_CAST_TIME_TICKS = 5;
   private static final int MULTI_CAST_SEGMENT_INTERVAL_TICKS = 11;
   private static final double MULTI_MELEE_CAST_RANGE = 3.5;
   private static final int TARGET_LOST_GRACE_TICKS = 10;
   private static final int SUMMON_RECALL_OUT_OF_COMBAT_TICKS = 200;
   private static final double TARGET_SEARCH_RANGE = 24.0;

   private FairySpellCaster() {
   }

   @Nullable
   public static SpellData readScroll(ItemStack stack) {
      if (stack != null && !stack.isEmpty() && stack.getItem() instanceof IScroll) {
         try {
            ISpellContainer container = ISpellContainer.get(stack);
            if (container != null && !container.isEmpty()) {
               SpellData data = container.getSpellAtIndex(0);
               if (data == null || data.getSpell() == null || data.getSpell() == SpellRegistry.none()) {
                  return null;
               } else {
                  return FairyConfig.isBlacklisted(data.getSpell().getSpellId()) ? null : data;
               }
            } else {
               return null;
            }
         } catch (Exception var3) {
            FairySpellbook.LOGGER.debug("Failed to read spell scroll {}", stack, var3);
            return null;
         }
      } else {
         return null;
      }
   }

   public static void syncSpellPowerMultiplier(TamableFairyEntity fairy, FairyState state) {
      double multiplier = (Double)FairyConfig.SPELL_POWER_MULTIPLIER.get();
      AttributeInstance instance = fairy.getAttribute((Attribute)AttributeRegistry.SPELL_POWER.get());
      if (instance != null) {
         boolean hasModifier = instance.getModifier(SPELL_POWER_UUID) != null;
         if (Math.abs(multiplier - 1.0) < 1.0E-4) {
            if (hasModifier) {
               instance.removeModifier(SPELL_POWER_UUID);
            }

            state.setLastAppliedPowerMultiplier(1.0);
         } else if (!hasModifier || !(Math.abs(state.getLastAppliedPowerMultiplier() - multiplier) < 1.0E-4)) {
            instance.removeModifier(SPELL_POWER_UUID);
            instance.addTransientModifier(new AttributeModifier(SPELL_POWER_UUID, "fairy_spell_power", multiplier - 1.0, Operation.MULTIPLY_TOTAL));
            state.setLastAppliedPowerMultiplier(multiplier);
         }
      }
   }

   public static CastOutcome cast(TamableFairyEntity fairy, FairyState state, int slot, SpellData data, @Nullable LivingEntity target, boolean melee) {
      if (!(fairy.level() instanceof ServerLevel level) || !FairyHelper.isCombatAlive(fairy) || data == null
         || state.isContinuousCasting() || state.isMultiCasting()) {
         return CastOutcome.FAILED;
      }
      // 辅助槽的“增益”和战斗槽的“近战”编号相同，必须同时判断槽位。
      melee = slot >= 0 && state.isCombatSlot(slot) && state.getSlotMode(slot) == FairyState.MODE_MELEE;
      return startCast(fairy, state, level, slot, data, target, melee, null);
   }

   /** 首段和重施都走相同的预检与吟唱。重施等待期间只保留多段会话，吟唱时由计时会话接管。 */
   private static CastOutcome startCast(TamableFairyEntity fairy, FairyState state, ServerLevel level, int slot, SpellData data,
      @Nullable LivingEntity target, boolean melee, @Nullable FairyState.MultiCastSession recast) {
      AbstractSpell spell = data.getSpell();
      if (spell == null || spell == SpellRegistry.none() || FairyConfig.isBlacklisted(spell.getSpellId())) {
         return CastOutcome.FAILED;
      }
      int rank = Math.max(1, data.getLevel());
      MagicData magic = state.getMagicData();
      boolean started = false;
      try {
         discardPendingTargetArea(magic);
         magic.resetCastingState();
         if (target != null) faceTarget(fairy, target);
         setupTargetData(fairy, spell, target, magic);
         if (!spell.checkPreCastConditions(level, rank, fairy, magic)) return CastOutcome.FAILED;

         int duration = castDuration(fairy, state, slot, spell, rank, melee, recast);
         magic.initiateCast(spell, rank, duration, CastSource.MOB, "mainhand");
         started = true;
         spell.onServerPreCast(level, rank, fairy, magic);
         UUID targetId = target == null ? null : target.getUUID();
         if (duration > 0) {
            // 复用持续施法的槽位、目标和中断链路，LONG 只在计时结束时释放一次。
            fairy.showCast(spell.getSpellId(), false, true);
            state.setContinuousCast(new FairyState.ContinuousCastSession(slot, data, targetId, melee));
            return CastOutcome.CONTINUOUS_STARTED;
         }
         return release(fairy, state, slot, data, targetId, melee, recast);
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to start fairy spell {}", spell.getSpellId(), error);
         if (started) complete(fairy, data, true);
         return CastOutcome.FAILED;
      } finally {
         if (!state.isContinuousCasting()) {
            discardPendingTargetArea(magic);
            magic.resetCastingState();
         }
      }
   }

   private static int castDuration(TamableFairyEntity fairy, FairyState state, int slot, AbstractSpell spell,
      int rank, boolean melee, @Nullable FairyState.MultiCastSession recast) {
      CastType type = spell.getCastType();
      if (type == CastType.CONTINUOUS) {
         return Math.max(1, spell.getEffectiveCastTime(rank, fairy));
      }
      if (slot >= 0 && fairy.skipsSpellChant(state.isCombatSlot(slot), state.getSlotMode(slot))) {
         return 0;
      }

      int duration = melee ? MELEE_CAST_TIME_TICKS
         : type == CastType.LONG ? Math.max(0, spell.getEffectiveCastTime(rank, fairy)) : 0;
      return recast == null ? duration : Math.min(duration, recast.getSegmentIntervalTicks());
   }

   private static void complete(TamableFairyEntity fairy, SpellData data, boolean cancelled) {
      AbstractSpell spell = data.getSpell();
      try {
         spell.onServerCastComplete(fairy.level(), Math.max(1, data.getLevel()), fairy, fairy.getFairyState().getMagicData(), cancelled);
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to finish fairy spell {}", spell.getSpellId(), error);
      }
      if (cancelled) fairy.stopCastAnimation();
      else fairy.showCast(spell.getSpellId(), spell.getCastType() != CastType.INSTANT, false);
   }

   private static CastOutcome release(TamableFairyEntity fairy, FairyState state, int slot, SpellData data,
      @Nullable UUID targetId, boolean melee, @Nullable FairyState.MultiCastSession recast) {
      AbstractSpell spell = data.getSpell();
      int rank = Math.max(1, data.getLevel());
      int segments;
      int segmentIntervalTicks;
      if (recast == null) {
         int[] custom = fairy.getCustomMultiCastConfig(spell.getSpellId(), rank);
         if (custom != null && custom.length >= 3) {
            int minSegments = Math.max(1, Math.min(custom[0], custom[1]));
            int maxSegments = Math.max(minSegments, custom[1]);
            segments = minSegments + fairy.getRandom().nextInt(maxSegments - minSegments + 1);
            segmentIntervalTicks = Math.max(1, custom[2]);
         } else {
            segments = multiCastSegments(spell, rank, fairy);
            segmentIntervalTicks = MULTI_CAST_SEGMENT_INTERVAL_TICKS;
         }
      } else {
         segments = recast.getRemainingSegments();
         segmentIntervalTicks = Math.max(1, recast.getSegmentIntervalTicks());
      }
      Set<UUID> before = new HashSet<>(SummonManager.getSummons(fairy));
      castSpell(fairy, state, slot, spell, rank, targetId);
      // 召唤物要在收尾之前统计：complete() 会重置施法数据，召唤会话不能跟着一起丢。
      Set<UUID> summons = collectNewSummons(fairy, before);
      complete(fairy, data, false);
      if (fairy instanceof YoruEntity yoru && YoruEntity.BLOOD_STEP.equals(spell.getSpellId())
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
      if (!isValidCastTarget(yoru, target) || FairyHelper.isAlly(yoru, target)
         || FairyConfig.isBlacklisted(YoruEntity.ACUPUNCTURE)) {
         return;
      }

      AbstractSpell spell = SpellRegistry.getSpell(YoruEntity.ACUPUNCTURE);
      if (spell == null || spell == SpellRegistry.none()) {
         return;
      }

      // Keep the follow-up separate from Blood Step's teleport data and recast state.
      MagicData magic = new MagicData(true);
      magic.setSyncedData(new SyncedSpellData(yoru));
      int rank = spell.getMaxLevel();
      try {
         faceTarget(yoru, target);
         setupTargetData(yoru, spell, target, magic);
         if (!spell.checkPreCastConditions(level, rank, yoru, magic)) {
            return;
         }

         magic.initiateCast(spell, rank, 0, CastSource.MOB, "mainhand");
         spell.onServerPreCast(level, rank, yoru, magic);
         spell.onCast(level, rank, yoru, CastSource.MOB, magic);
         spell.onServerCastComplete(level, rank, yoru, magic, false);
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to cast Yoru's Acupuncture follow-up", error);
      } finally {
         discardPendingTargetArea(magic);
         magic.resetCastingState();
      }
   }

   public static void tickContinuousCast(TamableFairyEntity fairy, FairyState state, ServerLevel level) {
      FairyState.ContinuousCastSession session = state.getContinuousCast();
      if (session == null) return;
      long now = level.getGameTime();
      SpellData data = session.getSpellData();
      AbstractSpell spell = data.getSpell();
      MagicData magic = state.getMagicData();
      if (!FairyHelper.isCombatAlive(fairy) || !magic.isCasting() || state.getSpell(session.getSlot()).isEmpty()) {
         interruptContinuousCast(fairy, state, now);
         return;
      }
      LivingEntity target = resolveTarget(level, session.getTargetUuid());
      if (session.getTargetUuid() != null && !isValidCastTarget(fairy, target)) {
         // 锁定目标的吟唱，以及治疗、增益法术，不能把原有目标数据转给敌人。
         if (spell.getCastType() == CastType.LONG || session.isMelee() || !state.isCombatSlot(session.getSlot())
            || state.getSlotMode(session.getSlot()) == FairyState.MODE_SELF_BUFF) {
            interruptContinuousCast(fairy, state, now);
            return;
         }
         target = findReplacementTarget(fairy, level);
         if (target == null) {
            if (session.getTargetLostAt() < 0) session.setTargetLostAt(now);
            if (now - session.getTargetLostAt() >= TARGET_LOST_GRACE_TICKS) interruptContinuousCast(fairy, state, now);
            return;
         }
         session.setTargetUuid(target.getUUID());
         fairy.setTarget(target);
      }
      session.setTargetLostAt(-1L);
      if (target != null) faceTarget(fairy, target);
      int rank = Math.max(1, data.getLevel());
      try {
         magic.handleCastDuration();
         if (magic.isCasting()) spell.onServerCastTick(level, rank, fairy, magic);
         if (state.getContinuousCast() != session) return;
         int remaining = magic.getCastDurationRemaining();
         if (!magic.isCasting()) {
            interruptContinuousCast(fairy, state, now);
         } else if (remaining <= 0) {
            finishContinuousCast(fairy, state, now, false);
         } else if (spell.getCastType() == CastType.CONTINUOUS && (remaining + 1) % CONTINUOUS_CAST_TICK_INTERVAL == 0) {
            setupTargetData(fairy, spell, target, magic);
            castSpell(fairy, state, session.getSlot(), spell, rank, session.getTargetUuid());
         }
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Fairy cast tick failed for {}", spell.getSpellId(), error);
         interruptContinuousCast(fairy, state, now);
      }
   }

   private static void castSpell(TamableFairyEntity fairy, FairyState state, int slot, AbstractSpell spell, int rank, @Nullable UUID targetId) {
      CirnoEntity attacker = null;
      if (!(spell instanceof PerfectFreezeSpell) && fairy instanceof CirnoEntity cirno
         && fairy.level() instanceof ServerLevel level && targetId != null && state.isCombatSlot(slot)) {
         int mode = state.getSlotMode(slot);
         if (mode == FairyState.MODE_RANGED || mode == FairyState.MODE_MELEE) {
            LivingEntity target = resolveTarget(level, targetId);
            if (isValidCastTarget(fairy, target) && !FairyHelper.isAlly(fairy, target)) {
               attacker = cirno;
            }
         }
      }
      spell.onCast(fairy.level(), rank, fairy, CastSource.MOB, state.getMagicData());
      if (attacker != null) {
         attacker.playSpellAttackVoice();
      }
   }

   public static void interruptContinuousCast(TamableFairyEntity fairy, FairyState state, long now) {
      if (!state.isContinuousCasting()) {
         discardPendingTargetArea(state.getMagicData());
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
      if (session.getTargetUuid() != null && !isValidCastTarget(fairy, target)) {
         if (!state.isCombatSlot(slot) || state.getSlotMode(slot) == FairyState.MODE_SELF_BUFF) {
            finishMultiCast(fairy, state, now, true);
            return;
         }
         target = findReplacementTarget(fairy, level);
         if (target == null) {
            if (session.getTargetLostAt() < 0) session.setTargetLostAt(now);
            if (now - session.getTargetLostAt() >= TARGET_LOST_GRACE_TICKS) finishMultiCast(fairy, state, now, true);
            return;
         }
         session.setTargetUuid(target.getUUID());
         fairy.setTarget(target);
      }
      session.setTargetLostAt(-1L);
      if (target != null) faceTarget(fairy, target);
      SpellData data = session.getSpellData();
      AbstractSpell spell = data.getSpell();
      int chant = spell.getCastType() == CastType.CONTINUOUS ? 0
         : castDuration(fairy, state, slot, spell, Math.max(1, data.getLevel()), session.isMelee(), session);
      long nextStart = session.getNextSegmentAt() - chant;
      if (session.isMelee() && (now < nextStart || target != null && fairy.distanceTo(target) > MULTI_MELEE_CAST_RANGE)) {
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
      SpellData data = session.getSpellData();
      if (cancelled) fairy.stopCastAnimation();
      long cooldown = cooldownTicks(fairy, data);
      state.setSpellCooldown(session.getSlot(), now + cooldown, cooldown);
      FairyBehaviour.onCastFinished(fairy, state, now, !cancelled && session.isMelee());
   }

   private static int multiCastSegments(AbstractSpell spell, int spellLevel, TamableFairyEntity fairy) {
      try {
         return Math.max(1, spell.getRecastCount(spellLevel, fairy));
      } catch (Exception error) {
         FairySpellbook.LOGGER.debug("Failed to read recast count for spell {}", spell.getSpellId(), error);
         return 1;
      }
   }

   private static void finishContinuousCast(TamableFairyEntity fairy, FairyState state, long now, boolean cancelled) {
      FairyState.ContinuousCastSession session = state.getContinuousCast();
      if (session == null) return;
      state.setContinuousCast(null);
      SpellData data = session.getSpellData();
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
         FairySpellbook.LOGGER.debug("Failed to release fairy spell {}", data.getSpell().getSpellId(), error);
         cancelled = true;
         complete(fairy, data, true);
      } finally {
         discardPendingTargetArea(state.getMagicData());
         state.getMagicData().resetCastingState();
      }
      if (recast != null) {
         finishMultiCast(fairy, state, now, cancelled);
      } else {
         long cooldown = cooldownTicks(fairy, data);
         state.setSpellCooldown(session.getSlot(), now + cooldown, cooldown);
         FairyBehaviour.onCastFinished(fairy, state, now, !cancelled && session.isMelee());
      }
   }

   @Nullable
   private static LivingEntity findReplacementTarget(TamableFairyEntity fairy, ServerLevel level) {
      UUID ownerId = fairy.getOwnerUUID();
      if (ownerId != null) {
         Player owner = level.getPlayerByUUID(ownerId);
         if (owner != null) {
            LivingEntity ownerTarget = owner.getLastHurtMob();
            if (isReplacementCandidate(fairy, ownerTarget)) {
               return ownerTarget;
            }

            LivingEntity hurtBy = owner.getLastHurtByMob();
            if (isReplacementCandidate(fairy, hurtBy)) {
               return hurtBy;
            }
         }
      }

      if (fairy instanceof YoruEntity) {
         return null;
      }

      List<LivingEntity> candidates = level.getEntitiesOfClass(
         LivingEntity.class,
         fairy.getBoundingBox().inflate(TARGET_SEARCH_RANGE),
         entity -> entity instanceof Enemy && entity != fairy && FairyHelper.isCombatAlive(entity)
            && !FairyHelper.isAlly(fairy, entity) && !FairyConfig.isAutoAttackBlacklisted(entity.getType())
      );
      LivingEntity best = null;
      double bestDistance = Double.MAX_VALUE;

      for (LivingEntity candidate : candidates) {
         if (isReplacementCandidate(fairy, candidate)) {
            double distance = fairy.distanceToSqr(candidate);
            if (distance < bestDistance) {
               bestDistance = distance;
               best = candidate;
            }
         }
      }

      return best;
   }

   private static boolean isReplacementCandidate(TamableFairyEntity fairy, @Nullable LivingEntity candidate) {
      return candidate != null
         && candidate != fairy
         && FairyHelper.isAttackableTarget(candidate)
         && !FairyHelper.isAlly(fairy, candidate)
         && !((double)fairy.distanceTo(candidate) > 32.0);
   }

   private static boolean isValidCastTarget(TamableFairyEntity fairy, @Nullable LivingEntity target) {
      return target != null && FairyHelper.isCombatAlive(target)
         && (FairyHelper.isAttackableTarget(target) || FairyHelper.isAlly(fairy, target))
         && fairy.distanceToSqr(target) <= 32.0 * 32.0;
   }

   private static Set<UUID> collectNewSummons(TamableFairyEntity fairy, @Nullable Set<UUID> before) {
      Set<UUID> current = new HashSet<>(SummonManager.getSummons(fairy));
      if (before != null) {
         current.removeAll(before);
      }

      return current;
   }

   private static boolean isSummonSpell(AbstractSpell spell, Set<UUID> newSummons) {
      if (newSummons != null && !newSummons.isEmpty()) {
         return true;
      } else if (spell instanceof FairyFeastSpell) {
         // 妖精盛宴的召唤物可能已经被收掉，法术本身仍然是召唤类法术。
         return true;
      } else {
         String id = spell.getSpellId();
         if (id == null) {
            return false;
         } else {
            String path = id.contains(":") ? id.substring(id.indexOf(58) + 1) : id;
            return path.contains("summon") || path.contains("raise_dead") || path.contains("fairy_feast");
         }
      }
   }

   public static boolean isBlockedByActiveSummon(FairyState state, @Nullable SpellData data) {
      if (state != null && data != null && data.getSpell() != null) {
         FairyState.SummonSession session = state.getSummonSession();
         if (session != null && session.getSpellData() != null && session.getSpellData().getSpell() != null) {
            return session.getSpellData().getSpell().getSpellId().equals(data.getSpell().getSpellId());
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean hasLivingSummon(TamableFairyEntity fairy, FairyState.SummonSession session, ServerLevel level) {
      Set<UUID> uuids = new HashSet<>(session.getSummons());
      uuids.addAll(SummonManager.getSummons(fairy));

      for (UUID uuid : uuids) {
         Entity entity = level.getEntity(uuid);
         if (entity != null && !entity.isRemoved()) {
            return true;
         }
      }

      return false;
   }

   public static void tickSummonSession(TamableFairyEntity fairy, FairyState state, ServerLevel level, long now) {
      FairyState.SummonSession session = state.getSummonSession();
      if (session == null) {
         session = adoptSummons(fairy, state, level, now);
         if (session == null) {
            return;
         }
      }

      if (!hasLivingSummon(fairy, session, level)) {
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
      Set<UUID> tracked = SummonManager.getSummons(fairy);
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
      SpellData data = null;
      for (int i = 0; i < state.getSpellSlotCount(); i++) {
         SpellData candidate = readScroll(state.getSpell(i));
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
      LivingEntity target = fairy.getTarget();
      if (target == null || target == fairy || !FairyHelper.isCombatAlive(target)) {
         return false;
      }

      return !FairyHelper.isAlly(fairy, target) && !((double)fairy.distanceTo(target) > 48.0);
   }

   public static void recallSummons(TamableFairyEntity fairy, FairyState state, ServerLevel level, long now) {
      // 即使还没有记录到召唤会话，也要把 SummonManager 里属于这只妖精的召唤物一起收回来。
      Set<UUID> uuids = new HashSet<>(SummonManager.getSummons(fairy));
      FairyState.SummonSession session = state.getSummonSession();
      if (session != null) {
         uuids.addAll(session.getSummons());
      }

      for (UUID uuid : uuids) {
         Entity entity = level.getEntity(uuid);
         if (entity != null && !entity.isRemoved()) {
            if (entity instanceof IMagicSummon summon) {
               try {
                  summon.onUnSummon();
               } catch (Exception var10) {
                  entity.discard();
               }
            } else {
               entity.discard();
            }

            try {
               SummonManager.removeSummon(entity);
            } catch (Exception var9) {
               FairySpellbook.LOGGER.debug("Failed to untrack recalled summon {}", entity.getUUID(), var9);
            }
         }
      }

      state.setSummonSession(null);
      state.setLastCombatTick(now);
   }

   public static long cooldownTicks(TamableFairyEntity fairy, SpellData data) {
      if (data != null && data.getSpell() != null) {
         int base;
         try {
            base = data.getSpell().getSpellCooldown();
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
            double cdrAttr = fairy.getAttributeValue((Attribute)AttributeRegistry.COOLDOWN_REDUCTION.get());
            return Math.max(0.1, 2.0 - Utils.softCapFormula(cdrAttr));
         } catch (Exception var3) {
            FairySpellbook.LOGGER.debug("Failed to compute cooldown factor for {}", fairy.getUUID(), var3);
            return 1.0;
         }
      }
   }

   private static void setupTargetData(TamableFairyEntity fairy, AbstractSpell spell, @Nullable LivingEntity target, MagicData magicData) {
      if (target != null) {
         // 持续施法期间，法术自己可能会把附加施法数据设成锥形弹体、瞄准数据、星落区域等；
         // 这些数据不能被我们的目标数据覆盖，否则原来的特效实体就再也拿不到、不会被清理。
         ICastData currentCastData = magicData.getAdditionalCastData();
         if (currentCastData != null && currentCastData.getClass() != TargetEntityCastData.class) {
            return;
         }

         String spellId = spell.getSpellId();
         if ("irons_spellbooks:teleport".equals(spellId) || spellId.contains("step")) {
            setTeleportLocationBehindTarget(fairy, target, magicData);
         } else if ("irons_spellbooks:starfall".equals(spellId)) {
            Vec3 groundPos = Utils.moveToRelativeGroundLevel(fairy.level(), target.position(), 12);
            magicData.setAdditionalCastData(new StarfallCastData(groundPos));
         } else if ("irons_spellbooks:scorch".equals(spellId)) {
            discardPendingTargetArea(magicData);
            Vec3 pos = target.position();
            TargetedAreaEntity area = TargetedAreaEntity.createTargetAreaEntity(fairy.level(), pos, 2.5F, Utils.packRGB(spell.getTargetingColor()));
            magicData.setAdditionalCastData(new TargetAreaCastData(pos, area));
         } else {
            magicData.setAdditionalCastData(new TargetEntityCastData(target));
         }
      }
   }

   private static void setTeleportLocationBehindTarget(TamableFairyEntity fairy, LivingEntity target, MagicData magicData) {
      int distance = 8;
      Vec3 teleportPos = target.position();

      for (int i = 0; i < 16; i++) {
         Vec3 randomness = Utils.getRandomVec3((double)(0.15F * (float)i)).multiply(1.0, 0.0, 1.0);
         Vec3 candidate = Utils.moveToRelativeGroundLevel(
            fairy.level(),
            target.position()
               .subtract(
                  new Vec3(0.0, 0.0, (double)((float)distance / (float)(i / 5 + 1)))
                     .yRot(-(target.getYRot() + (float)(i * 45)) * (float) (Math.PI / 180.0))
               )
               .add(randomness),
            5
         );
         candidate = new Vec3(candidate.x, candidate.y + 0.1, candidate.z);
         AABB box = fairy.getBoundingBox().move(candidate.subtract(fairy.position()));
         if (!fairy.level().collidesWithSuffocatingBlock(fairy, box.inflate(-0.05))) {
            teleportPos = candidate;
            break;
         }
      }

      magicData.setAdditionalCastData(new TeleportData(teleportPos));
   }

   private static void discardPendingTargetArea(@Nullable MagicData magicData) {
      if (magicData != null && magicData.getAdditionalCastData() instanceof TargetAreaCastData oldArea) {
         TargetedAreaEntity area = oldArea.getCastingEntity();
         if (area != null && !area.isRemoved()) {
            area.discard();
         }
      }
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
