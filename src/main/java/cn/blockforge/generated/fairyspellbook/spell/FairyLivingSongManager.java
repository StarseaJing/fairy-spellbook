package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.network.ModNetwork;
import cn.blockforge.generated.fairyspellbook.network.SongMusicPacket;
import io.redspace.ironsspellbooks.api.item.IScroll;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.PacketDistributor;

/**
 * 「生灵颂歌」的服务端逻辑：记录每个玩家的歌唱会话，并随当前歌唱妖精数量动态维护以下效果。
 * <ul>
 *   <li>施法者本人：按法术等级获得每只妖精 +30%/+40%/+50% 的法力恢复速度、+5%/+10%/+15% 的法术冷却缩减，
 *       每秒恢复等同于歌唱妖精数量的生命值（每只 1 点）；夜视效果持续时间为无限，歌唱结束后再移除；</li>
 *   <li>参与歌唱的女仆妖精：唯一获得十级生命恢复的对象，同时清除其他生物的仇恨、只播放歌唱动画；</li>
 *   <li>施法者 32 格内的己方宠物、女仆、法术召唤物和未参与歌唱的女仆妖精：只获得和主人一样的加成
 *       （每秒回血、无限夜视、法力恢复与法术冷却缩减属性），不会获得十级生命恢复；法力恢复和冷却缩减写在
 *       铁魔法的属性上，女仆也能获得同样的加成；</li>
 *   <li>音乐播放/停止的同步包，以及施法卷轴的保留与消耗逻辑。</li>
 * </ul>
 */
public final class FairyLivingSongManager {
   /** 最长持续 50 秒。 */
   public static final int DURATION_TICKS = 1000;
   /** 起唱时选择的半径（格）。 */
   public static final int CAST_RADIUS = 32;
   /** 友方受益范围（格）：施法者周围的己方宠物、女仆、未歌唱的己方女仆妖精。 */
   private static final double ALLY_RADIUS = CAST_RADIUS;
   private static final double MAINTAIN_RADIUS = 48.0;
   private static final double MUSIC_RANGE = 64.0;
   /** 各等级下每只歌唱妖精提供的法力恢复速度加成（1~3 级）。 */
   private static final double[] MANA_REGEN_PER_FAIRY = {0.30, 0.40, 0.50};
   /** 各等级下每只歌唱妖精提供的法术冷却缩减加成（1~3 级）。 */
   private static final double[] COOLDOWN_REDUCTION_PER_FAIRY = {0.05, 0.10, 0.15};
   /** 歌唱期间每只妖精每秒恢复的生命值，所有等级相同。 */
   public static final double HEAL_PER_FAIRY = 1.0;
   private static final UUID MANA_REGEN_UUID = UUID.fromString("7d1a0c33-5a44-4f7b-9a3c-2f8e6b1d4c55");
   private static final UUID COOLDOWN_REDUCTION_UUID = UUID.fromString("b2f4e8d1-9c37-4a5b-8e60-1d2c3a4b5c6d");
   private static final Map<UUID, SongSession> SESSIONS = new HashMap<>();

   private FairyLivingSongManager() {
   }

   /** 找施法者周围 32 格内、属于施法者的已经驯服且活着的女仆妖精。 */
   public static List<TamableFairyEntity> findSingers(ServerLevel level, ServerPlayer caster) {
      List<TamableFairyEntity> result = new ArrayList<>();

      for (TamableFairyEntity fairy : level.getEntitiesOfClass(
         TamableFairyEntity.class,
         caster.getBoundingBox().inflate(CAST_RADIUS),
         candidate -> candidate.isAlive()
            && candidate.isTame()
            && candidate.canJoinLivingSong()
            && caster.getUUID().equals(candidate.getOwnerUUID())
            && candidate.distanceToSqr(caster) <= (double)(CAST_RADIUS * CAST_RADIUS)
      )) {
         result.add(fairy);
      }

      return result;
   }

   public static boolean hasSession(UUID playerId) {
      return SESSIONS.containsKey(playerId);
   }

   /** 把传入的法术等级限制在 1~3 级之间。 */
   public static int clampSpellLevel(int spellLevel) {
      return Math.max(1, Math.min(MANA_REGEN_PER_FAIRY.length, spellLevel));
   }

   /** 该等级下每只歌唱妖精提供的法力恢复速度加成（1 级 +30%、2 级 +40%、3 级 +50%）。 */
   public static double manaRegenPerFairy(int spellLevel) {
      return MANA_REGEN_PER_FAIRY[clampSpellLevel(spellLevel) - 1];
   }

   /** 该等级下每只歌唱妖精提供的法术冷却缩减加成（1 级 +5%、2 级 +10%、3 级 +15%）。 */
   public static double cooldownReductionPerFairy(int spellLevel) {
      return COOLDOWN_REDUCTION_PER_FAIRY[clampSpellLevel(spellLevel) - 1];
   }

   /** 标记本次歌唱是从卷轴起唱的：卷轴先留着给第二段「取消」用，歌唱结束时再补扣。 */
   public static void markScrollPreserved(ServerPlayer player) {
      if (player == null) {
         return;
      }

      SongSession session = SESSIONS.get(player.getUUID());
      if (session != null) {
         session.preservedScroll = true;
      }
   }

   public static boolean startSong(ServerLevel level, ServerPlayer caster, List<TamableFairyEntity> fairies, int spellLevel) {
      if (fairies.isEmpty()) {
         return false;
      }

      stopSong(caster, true);
      SongSession session = new SongSession(level, level.getGameTime(), clampSpellLevel(spellLevel));
      MobEffectInstance existingNightVision = caster.getEffect(MobEffects.NIGHT_VISION);
      session.preExistingNightVision = existingNightVision != null;
      session.preExistingNightVisionDuration = existingNightVision != null ? existingNightVision.getDuration() : 0;
      for (TamableFairyEntity fairy : fairies) {
         if (fairy == null || !fairy.isAlive()) {
            continue;
         }

         // 从 4 个歌唱动画（iss.singing1~4）里随机挑一个。
         int anim = 1 + level.getRandom().nextInt(4);
         session.fairies.put(fairy.getUUID(), anim);
         beginFairySinging(level, fairy, anim);
      }

      if (session.fairies.isEmpty()) {
         return false;
      }

      SESSIONS.put(caster.getUUID(), session);
      refreshBuffs(level, caster, session, session.fairies.size(), false);
      applyNightVision(caster, session);
      broadcastMusic(level, caster, session, true);
      level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.2F, 1.0F);
      return true;
   }

   /**
    * 结束歌唱。
    *
    * @param consumePreservedScroll 若本次歌唱是从卷轴起唱、且卷轴还保留着（主动取消时铁魔法已经扣过了），
    *                               是否从背包里补扣一张；主动取消传 false，超时/死亡/下线传 true。
    */
   public static void stopSong(ServerPlayer player, boolean consumePreservedScroll) {
      if (player == null) {
         return;
      }

      SongSession session = SESSIONS.remove(player.getUUID());
      if (session == null) {
         return;
      }

      if (session.preservedScroll && consumePreservedScroll) {
         consumeSongScroll(player);
      }

      // 玩家换维度后，参与歌唱的妖精仍可能留在起唱的世界。
      ServerLevel level = session.level;
      for (UUID id : session.fairies.keySet()) {
         Entity entity = level.getEntity(id);
         if (entity instanceof TamableFairyEntity fairy) {
            endFairySinging(level, fairy);
         }
      }

      // 收回给附近己方宠物 / 女仆 / 未歌唱女仆妖精加的效果与属性。
      for (UUID id : session.buffedAllies) {
         removeAllyBuffs(session, id);
      }

      broadcastMusic(level, player, session, false);

      updateSpellAttributes(player, session.spellLevel, 0);
      removeNightVision(player, session);
   }

   /** 从玩家背包里扣掉一张「生灵颂歌」卷轴（超时等没经过铁魔法扣卷轴的情况）。 */
   private static void consumeSongScroll(ServerPlayer player) {
      if (player.isCreative()) {
         return;
      }

      Inventory inventory = player.getInventory();

      for (int i = 0; i < inventory.getContainerSize(); i++) {
         ItemStack stack = inventory.getItem(i);
         if (isLivingSongScroll(stack)) {
            stack.shrink(1);
            return;
         }
      }
   }

   private static boolean isLivingSongScroll(ItemStack stack) {
      if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof IScroll)) {
         return false;
      }

      SpellData data = FairySpellCaster.readScroll(stack);
      return data != null && data.getSpell() != null && "fairy_spellbook:living_song".equals(data.getSpell().getSpellId());
   }

   public static void tick(ServerPlayer player) {
      SongSession session = SESSIONS.get(player.getUUID());
      if (session == null) {
         return;
      }

      if (!(player.level() instanceof ServerLevel level) || level != session.level) {
         stopSong(player, true);
         return;
      }

      long now = level.getGameTime();
      if (!player.isAlive() || now - session.startTick >= DURATION_TICKS) {
         stopSong(player, true);
         return;
      }

      Iterator<Map.Entry<UUID, Integer>> iterator = session.fairies.entrySet().iterator();

      while (iterator.hasNext()) {
         Map.Entry<UUID, Integer> entry = iterator.next();
         Entity entity = level.getEntity(entry.getKey());
         TamableFairyEntity fairy = entity instanceof TamableFairyEntity candidate ? candidate : null;
         boolean valid = fairy != null
            && fairy.isAlive()
            && fairy.isTame()
            && player.getUUID().equals(fairy.getOwnerUUID())
            && fairy.getSingingAnim() == entry.getValue()
            && fairy.distanceToSqr(player) <= MAINTAIN_RADIUS * MAINTAIN_RADIUS;
         if (!valid) {
            if (fairy != null) {
               endFairySinging(level, fairy);
            }

            iterator.remove();
         }
      }

      int count = session.fairies.size();
      if (count <= 0) {
         stopSong(player, true);
         return;
      }

      if (session.tick % 20 == 0) {
         for (UUID id : session.fairies.keySet()) {
            Entity entity = level.getEntity(id);
            if (entity instanceof TamableFairyEntity fairy) {
               // 十级生命恢复效果，每秒刷新一次保证持续到歌唱结束。
               fairy.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 9, false, false, false));
               level.sendParticles(
                  ParticleTypes.NOTE,
                  fairy.getX(),
                  fairy.getY() + 1.1,
                  fairy.getZ(),
                  2,
                  0.3,
                  0.3,
                  0.3,
                  0.02
               );
            }
         }

         // 每秒恢复：每只歌唱妖精 1 点生命（所有等级相同）；同时续上夜视效果。
         if (player.getHealth() < player.getMaxHealth()) {
            player.heal((float)(HEAL_PER_FAIRY * (double)count));
         }

         applyNightVision(player, session);
      }

      // 起唱和歌手数量变化时立即同步铁魔法属性，但不额外触发每秒回血。
      if (session.tick % 20 == 0 || session.appliedCount != count) {
         refreshBuffs(level, player, session, count, session.tick % 20 == 0);
      }

      if (session.tick % 5 == 0) {
         for (UUID id : session.fairies.keySet()) {
            Entity entity = level.getEntity(id);
            if (entity instanceof TamableFairyEntity fairy) {
               clearAggro(level, fairy);
            }
         }
      }

      session.tick++;
   }

   private static void beginFairySinging(ServerLevel level, TamableFairyEntity fairy, int anim) {
      long now = level.getGameTime();
      FairyState state = fairy.getFairyState();
      fairy.setSingingAnim(anim);
      if (fairy.isFairySitting()) {
         // 待机中的妖精被选中一起歌唱时，依旧待在原地待机，不解除待机、也不飘起来跟随。
         fairy.setNoAi(true);
         fairy.setNoGravity(false);
         fairy.getNavigation().stop();
         fairy.setDeltaMovement(0.0, 0.0, 0.0);
      } else {
         fairy.setNoAi(false);
         fairy.setNoGravity(true);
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
      fairy.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 40, 9, false, false, false));
      level.sendParticles(
         ParticleTypes.HAPPY_VILLAGER, fairy.getX(), fairy.getY() + 1.0, fairy.getZ(), 12, 0.4, 0.5, 0.4, 0.03
      );
   }

   private static void endFairySinging(ServerLevel level, TamableFairyEntity fairy) {
      if (fairy.getSingingAnim() <= 0) {
         return;
      }

      fairy.setSingingAnim(0);
      MobEffectInstance regeneration = fairy.getEffect(MobEffects.REGENERATION);
      if (regeneration != null && regeneration.getAmplifier() >= 9) {
         fairy.removeEffect(MobEffects.REGENERATION);
      }

      fairy.clearTarget();
      level.sendParticles(ParticleTypes.POOF, fairy.getX(), fairy.getY() + 0.8, fairy.getZ(), 6, 0.25, 0.3, 0.25, 0.02);
   }

   private static void clearAggro(ServerLevel level, TamableFairyEntity fairy) {
      List<Mob> mobs = level.getEntitiesOfClass(Mob.class, fairy.getBoundingBox().inflate(32.0), mob -> mob.getTarget() == fairy);

      for (Mob mob : mobs) {
         mob.setTarget(null);
      }

      if (fairy.getLastHurtByMob() != null) {
         fairy.setLastHurtByMob(null);
      }

      if (fairy.getLastHurtMob() != null) {
         fairy.setLastHurtMob(null);
      }
   }

   /**
    * 刷新附近己方盟友的效果：玩家的宠物（驯服的狼、猫、马、鹦鹉等）、女仆，
    * 以及未处于歌唱状态的己方女仆妖精。
    * 它们只获得和主人一样的加成——每秒按歌唱妖精数量回血、无限夜视，以及铁魔法的法力恢复 /
    * 法术冷却缩减属性（按歌唱妖精数量和法术等级加成）；十级生命恢复只给参与歌唱的女仆妖精。
    */
   private static void refreshBuffs(ServerLevel level, ServerPlayer player, SongSession session, int singerCount, boolean heal) {
      session.appliedCount = singerCount;
      updateSpellAttributes(player, session.spellLevel, singerCount);
      Set<UUID> current = new HashSet<>();
      double radiusSq = ALLY_RADIUS * ALLY_RADIUS;
      List<LivingEntity> allies = level.getEntitiesOfClass(
         LivingEntity.class,
         player.getBoundingBox().inflate(ALLY_RADIUS),
         candidate -> candidate != player
            && candidate.isAlive()
            && candidate.distanceToSqr(player) <= radiusSq
            && isOwnedBy(player, candidate)
            && !session.fairies.containsKey(candidate.getUUID())
      );

      for (LivingEntity ally : allies) {
         current.add(ally.getUUID());
         applyAllyBuffs(ally, session.spellLevel, singerCount, heal);
      }

      Iterator<UUID> iterator = session.buffedAllies.iterator();

      while (iterator.hasNext()) {
         UUID id = iterator.next();
         if (current.contains(id)) {
            continue;
         }

         removeAllyBuffs(session, id);

         iterator.remove();
      }

      session.buffedAllies.addAll(current);
   }

   /** 是否属于该玩家的己方生物：驯服的宠物（狼、猫、马、鹦鹉等）、女仆、女仆妖精、法术召唤物。 */
   private static boolean isOwnedBy(ServerPlayer player, LivingEntity entity) {
      if (entity instanceof Player) {
         return false;
      }

      if (entity instanceof TamableFairyEntity fairy) {
         return fairy.isTame() && player.getUUID().equals(fairy.getOwnerUUID());
      }

      if (entity instanceof OwnableEntity ownable) {
         // TamableAnimal（原版宠物、女仆、Touhou Little Maid 的女仆）以及 AbstractHorse 等都实现了 OwnableEntity。
         return player.getUUID().equals(ownable.getOwnerUUID());
      }

      // 铁魔法召唤出来的仆从：通过召唤者 UUID 认主人。
      Entity summonOwner = SummonManager.getOwner(entity);
      if (summonOwner != null) {
         return player.getUUID().equals(summonOwner.getUUID());
      }

      return player.isAlliedTo(entity);
   }

   private static void applyAllyBuffs(LivingEntity ally, int spellLevel, int singerCount, boolean heal) {
      // 十级生命恢复只给参与歌唱的女仆妖精；其他盟友只获得和主人一样的加成：
      // 每秒按歌唱妖精数量回血、无限夜视，以及铁魔法的法力恢复 / 法术冷却缩减属性。
      if (heal && ally.getHealth() < ally.getMaxHealth()) {
         ally.heal((float)(HEAL_PER_FAIRY * (double)singerCount));
      }

      MobEffectInstance nightVision = ally.getEffect(MobEffects.NIGHT_VISION);
      if (nightVision == null || !nightVision.isInfiniteDuration() || nightVision.getAmplifier() != 0) {
         ally.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
      }

      updateSpellAttributes(ally, spellLevel, singerCount);
   }

   private static void removeAllyBuffs(SongSession session, UUID id) {
      // 女仆可能已跟随主人换维度；只查找已加载的实体，不强制加载区块。
      for (ServerLevel level : session.level.getServer().getAllLevels()) {
         if (!(level.getEntity(id) instanceof LivingEntity ally)) continue;
         MobEffectInstance nightVision = ally.getEffect(MobEffects.NIGHT_VISION);
         if (nightVision != null && nightVision.isInfiniteDuration() && nightVision.getAmplifier() == 0 && !nightVision.isAmbient()) {
            ally.removeEffect(MobEffects.NIGHT_VISION);
         }
         updateSpellAttributes(ally, session.spellLevel, 0);
         return;
      }
   }

   private static void updateSpellAttributes(LivingEntity target, int spellLevel, int count) {
      updateSpellAttributes(target.getAttribute(AttributeRegistry.MANA_REGEN.get()),
         target.getAttribute(AttributeRegistry.COOLDOWN_REDUCTION.get()), spellLevel, count);
   }

   /** 玩家和女仆共用相同的瞬时修饰器；数量归零仅撤销本次歌唱的加成。 */
   static void updateSpellAttributes(AttributeInstance mana, AttributeInstance cooldown, int spellLevel, int count) {
      updateModifier(mana, MANA_REGEN_UUID, "fairy_living_song_mana_regen",
         manaRegenPerFairy(spellLevel) * count, Operation.MULTIPLY_TOTAL);
      updateModifier(cooldown, COOLDOWN_REDUCTION_UUID, "fairy_living_song_cooldown_reduction",
         cooldownReductionPerFairy(spellLevel) * count, Operation.ADDITION);
   }

   private static void updateModifier(AttributeInstance instance, UUID id, String name, double amount, Operation operation) {
      if (instance == null) return;
      AttributeModifier current = instance.getModifier(id);
      if (current != null) {
         if (current.getAmount() == amount && current.getOperation() == operation) return;
         instance.removeModifier(id);
      }
      if (amount > 0) instance.addTransientModifier(new AttributeModifier(id, name, amount, operation));
   }

   private static void applyNightVision(ServerPlayer player, SongSession session) {
      // 歌唱期间夜视固定为无限时长（HUD 显示 **:**），结束后统一取消。
      MobEffectInstance current = player.getEffect(MobEffects.NIGHT_VISION);
      if (current == null || !current.isInfiniteDuration() || current.getAmplifier() != 0) {
         player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
      }

      session.nightVisionApplied = true;
   }

   /** 结束歌唱后取消无限夜视；玩家原本就有（或中途喝了夜视药水）的夜视按时长补回。 */
   private static void removeNightVision(ServerPlayer player, SongSession session) {
      if (!session.nightVisionApplied) {
         return;
      }

      MobEffectInstance effect = player.getEffect(MobEffects.NIGHT_VISION);
      if (effect == null || !effect.isInfiniteDuration() || effect.getAmplifier() != 0 || effect.isAmbient()) {
         // 不是歌唱期间加上的那层无限夜视（比如中途喝了夜视药水），就不动它。
         return;
      }

      player.removeEffect(MobEffects.NIGHT_VISION);
      if (session.preExistingNightVision) {
         int remaining = remainingNightVision(session.preExistingNightVisionDuration, session.level.getGameTime() - session.startTick);
         if (remaining == MobEffectInstance.INFINITE_DURATION || remaining > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, remaining, 0, false, true, true));
         }
      }
   }

   static int remainingNightVision(int duration, long elapsed) {
      // 有限效果过期一刻后不能减成 -1（原版的永久效果标记）。
      if (duration == MobEffectInstance.INFINITE_DURATION) {
         return duration;
      }
      return (int)Math.max(0L, duration - Math.max(0L, elapsed));
   }

   private static void broadcastMusic(ServerLevel level, ServerPlayer caster, SongSession session, boolean start) {
      if (start) {
         for (ServerPlayer target : level.players()) {
            if (target != caster && target.distanceToSqr(caster) > MUSIC_RANGE * MUSIC_RANGE) {
               continue;
            }

            ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> target), new SongMusicPacket(true));
            session.listeners.add(target.getUUID());
         }
      } else {
         for (UUID id : session.listeners) {
            ServerPlayer target = level.getServer().getPlayerList().getPlayer(id);
            if (target != null) {
               ModNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> target), new SongMusicPacket(false));
            }
         }

         session.listeners.clear();
      }
   }

   private static final class SongSession {
      private final ServerLevel level;
      private final long startTick;
      private final int spellLevel;
      private final Map<UUID, Integer> fairies = new HashMap<>();
      private final Set<UUID> listeners = new HashSet<>();
      /** 当前正在吃生灵颂歌效果的己方盟友（宠物 / 女仆 / 未歌唱的己方女仆妖精）。 */
      private final Set<UUID> buffedAllies = new HashSet<>();
      private int tick;
      private int appliedCount;
      private boolean preservedScroll;
      private boolean preExistingNightVision;
      private int preExistingNightVisionDuration;
      private boolean nightVisionApplied;

      private SongSession(ServerLevel level, long startTick, int spellLevel) {
         this.level = level;
         this.startTick = startTick;
         this.spellLevel = spellLevel;
      }
   }
}
