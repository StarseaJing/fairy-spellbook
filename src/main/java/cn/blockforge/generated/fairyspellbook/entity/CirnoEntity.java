package cn.blockforge.generated.fairyspellbook.entity;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.ai.CirnoFreezeFrogGoal;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.network.CirnoVoicePacket;
import cn.blockforge.generated.fairyspellbook.spell.PerfectFreezeSpell;
import com.github.tartaricacid.touhoulittlemaid.init.InitItems;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.MoverType;

/**
 * 琪露诺：有别于女仆妖精的中立妖精。
 * <ul>
 *   <li>60 点生命、10 点护甲，野生个体平时游荡，不接受食物驯服；</li>
 *   <li>驯服后没有法术界面，只能蹲下切换行动模式；</li>
 *   <li>战斗与跟随的行动模式、飞行速度都和女仆妖精一样；</li>
 *   <li>可以吃生命联结效果，但不会被「生灵颂歌」选中一起歌唱；</li>
 *   <li>使用固定技能组（远程 6 个、近战 1 个、增幅 1 个、自愈 1 个、加成 1 个），卷轴全是最高等级；</li>
 *   <li>冰锥 3~6 连发（间隔 0.25 秒）、霜步 2~3 连发（间隔 0.5 秒）；</li>
 *   <li>免疫寒冷伤害，冰霜法术强度 +20%、冰霜法术抗性 +50%；</li>
 *   <li>死亡后掉落冰霜符文、雪球和女仆模组的力量点。</li>
 * </ul>
 */
public class CirnoEntity extends TamableFairyEntity {
   public static final int MAX_SUMMON_LEVEL = 3;
   private static final int BASE_MAX_HEALTH = 60;
   private static final int HEALTH_PER_SUMMON_LEVEL = 10;
   private static final String SUMMON_SPELL_LEVEL_TAG = "IceFairySpellLevel";
   private static final String NEXT_FROG_FREEZE_TAG = "NextFrogFreeze";
   private static final double BASE_ARMOR = 10.0;
   /** 冰霜法术强度 120%（+20%）。 */
   private static final double ICE_SPELL_POWER = 1.2;
   /** 冰霜法术抗性 150%（+50%，受到的冰霜法术伤害减半）。 */
   private static final double ICE_MAGIC_RESIST = 1.5;
   private static final int FROST_STEP_MIN_SHOTS = 2;
   private static final int FROST_STEP_MAX_SHOTS = 3;
   private static final int FROST_STEP_INTERVAL_TICKS = 10;
   private static final int ICICLE_MIN_SHOTS = 3;
   private static final int ICICLE_MAX_SHOTS = 6;
   private static final int ICICLE_INTERVAL_TICKS = 5;
   private static final int VOICE_COOLDOWN_TICKS = 80;
   private static final int SKILL_VOICE_COOLDOWN_TICKS = 160;
   private static final int HURT_VOICE_COOLDOWN_TICKS = 40;
   private static final ResourceKey<DamageType> ICE_MAGIC_DAMAGE = ResourceKey.create(
      Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "ice_magic")
   );
   private static final TagKey<DamageType> ICE_MAGIC_DAMAGE_TAG = TagKey.create(
      Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "ice_magic")
   );
   /** 固定技能组槽位：0~5 远程、6 近战、7 增幅（战斗 8 格）；8 自愈、9 加成（辅助 2 格）。 */
   public static final int FIXED_SPELL_SLOTS = 11;
   public static final int FIXED_COMBAT_SLOTS = 9;
   private static final String[] FIXED_SPELL_IDS = new String[]{
      "irons_spellbooks:icicle",
      "irons_spellbooks:cone_of_cold",
      "irons_spellbooks:frost_step",
      "irons_spellbooks:ray_of_frost",
      "irons_spellbooks:snowball",
      "irons_spellbooks:ice_block",
      "irons_spellbooks:frostwave",
      "irons_spellbooks:frostbite",
      FairySpellbook.MOD_ID + ":" + PerfectFreezeSpell.NAME,
      "irons_spellbooks:heal",
      "fairy_spellbook:fairy_blessing"
   };
   private static final int[] FIXED_SPELL_MODES = new int[]{
      FairyState.MODE_RANGED,
      FairyState.MODE_RANGED,
      FairyState.MODE_RANGED,
      FairyState.MODE_RANGED,
      FairyState.MODE_RANGED,
      FairyState.MODE_RANGED,
      FairyState.MODE_MELEE,
      FairyState.MODE_SELF_BUFF,
      FairyState.MODE_RANGED,
      FairyState.MODE_SELF_HEAL,
      FairyState.MODE_BOOST
   };

   private final Map<SoundEvent, Long> nextVoiceTick = new HashMap<>();
   private int summonSpellLevel = MAX_SUMMON_LEVEL;
   private long nextFrogFreeze;

   public CirnoEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
      super(entityType, level);
      this.initFixedLoadout();
   }

   @Override
   protected void registerGoals() {
      super.registerGoals();
      this.goalSelector.addGoal(1, new CirnoFreezeFrogGoal(this));
   }

   public boolean isFrogFreezeReady(long now) {
      return now >= this.nextFrogFreeze;
   }

   public void setNextFrogFreeze(long tick) {
      this.nextFrogFreeze = tick;
   }

   @Override
   protected SimpleParticleType getSummonParticle() {
      return ParticleTypes.SNOWFLAKE;
   }

   public void playSummonVoice() {
      this.playVoice(FairySpellbook.CIRNO_SUMMON_VOICE.get());
   }

   public void playSpellAttackVoice() {
      this.playVoice(FairySpellbook.CIRNO_ATTACK_VOICE.get(), SKILL_VOICE_COOLDOWN_TICKS);
   }

   public void playKillVoice() {
      this.playVoice(FairySpellbook.CIRNO_KILL_VOICE.get());
   }

   public void playPerfectFreezeVoice() {
      if (this.level() instanceof ServerLevel level) {
         CirnoVoicePacket.send(level, this, FairySpellbook.CIRNO_PERFECT_FREEZE_VOICE.get(), this.getSoundVolume());
      }
   }

   public boolean isChantingPerfectFreeze() {
      FairyState.ContinuousCastSession cast = this.getFairyState().getContinuousCast();
      return cast != null && cast.getSpellData().getSpell() instanceof PerfectFreezeSpell;
   }

   @Override
   public void move(MoverType type, Vec3 movement) {
      if (type == MoverType.SELF && !this.level().isClientSide && this.isChantingPerfectFreeze()) {
         movement = movement.scale(0.5);
      }
      super.move(type, movement);
   }

   @Nullable
   @Override
   protected SoundEvent getAmbientSound() {
      return null;
   }

   @Nullable
   @Override
   protected SoundEvent getDismissSound() {
      return null;
   }

   @Override
   protected void playHurtSound(DamageSource source) {
      this.playVoice(FairySpellbook.CIRNO_HURT_VOICE.get(), HURT_VOICE_COOLDOWN_TICKS);
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return null;
   }

   @Override
   protected SoundEvent getDeathSound() {
      return null;
   }

   @Override
   public void die(DamageSource source) {
      boolean wasDead = this.dead;
      super.die(source);
      if (!wasDead && this.dead) {
         this.playVoice(FairySpellbook.CIRNO_DEATH_VOICE.get());
      }
   }

   private void playVoice(SoundEvent voice) {
      this.playVoice(voice, VOICE_COOLDOWN_TICKS);
   }

   private void playVoice(SoundEvent voice, int cooldownTicks) {
      if (this.level() instanceof ServerLevel level && !this.isSilent() && !this.isSinging()) {
         long now = level.getGameTime();
         if (now >= this.nextVoiceTick.getOrDefault(voice, 0L)) {
            this.nextVoiceTick.put(voice, now + cooldownTicks);
            CirnoVoicePacket.send(level, this, voice, this.getSoundVolume());
         }
      }
   }

   public static AttributeSupplier.Builder createAttributes() {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
         .add(Attributes.FOLLOW_RANGE, 35.0)
         .add(Attributes.MOVEMENT_SPEED, 0.25)
         .add(Attributes.ATTACK_DAMAGE, 1.5)
         .add(Attributes.ARMOR, BASE_ARMOR)
         .add(Attributes.FLYING_SPEED, 0.4)
         .add(AttributeRegistry.ICE_SPELL_POWER.get(), ICE_SPELL_POWER)
         .add(AttributeRegistry.ICE_MAGIC_RESIST.get(), ICE_MAGIC_RESIST);
   }

   /** 固定技能组里指定法术的专属连发：冰锥 3~6 连发（间隔 0.25 秒）、霜步 2~3 连发（间隔 0.5 秒）。 */
   @Override
   public int[] getCustomMultiCastConfig(String spellId, int spellLevel) {
      if ("irons_spellbooks:frost_step".equals(spellId)) {
         return new int[]{FROST_STEP_MIN_SHOTS, FROST_STEP_MAX_SHOTS, FROST_STEP_INTERVAL_TICKS};
      }
      if ("irons_spellbooks:icicle".equals(spellId)) {
         return new int[]{ICICLE_MIN_SHOTS, ICICLE_MAX_SHOTS, ICICLE_INTERVAL_TICKS};
      }
      return null;
   }

   /** 免疫寒冷伤害：铁魔法的冰霜法术伤害和原版的冻结伤害都打不动她。 */
   @Override
   public boolean isInvulnerableTo(DamageSource source) {
      if (isColdDamage(source)) {
         return true;
      }
      return super.isInvulnerableTo(source);
   }

   /** 免疫寒冷，也不会在细雪里被冻住。 */
   @Override
   public boolean canFreeze() {
      return false;
   }

   private static boolean isColdDamage(DamageSource source) {
      if (source == null) {
         return false;
      }
      return source.is(ICE_MAGIC_DAMAGE_TAG)
         || source.is(ICE_MAGIC_DAMAGE)
         || source.is(DamageTypeTags.IS_FREEZING);
   }

   /** 死亡掉落：2~3 个冰霜符文、3~6 个雪球、4~8 个力量点。 */
   @Override
   protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
      super.dropCustomDeathLoot(source, looting, recentlyHit);
      if (this.level().isClientSide || this.isSummonedFairy()) {
         return;
      }
      this.dropRandomItem(ItemRegistry.ICE_RUNE.get(), 2, 3);
      this.dropRandomItem(Items.SNOWBALL, 3, 6);
      this.dropRandomItem(InitItems.POWER_POINT.get(), 4, 8);
      if (!this.isTame()) {
         int scrollRoll = this.random.nextInt(100);
         if (scrollRoll < 80) {
            this.dropSpellScroll(FairySpellbook.ICE_FAIRY_SPELL.get());
         }
         if (scrollRoll < 70) {
            this.dropSpellScroll(FairySpellbook.PERFECT_FREEZE_SPELL.get());
         }
      }
   }

   private void dropSpellScroll(AbstractSpell spell) {
      ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
      ISpellContainer.createScrollContainer(spell, 1, scroll);
      this.spawnAtLocation(scroll);
   }

   private void dropRandomItem(Item item, int min, int max) {
      if (item == null) {
         return;
      }
      int upper = Math.max(min, max);
      int count = min + this.random.nextInt(upper - min + 1);
      if (count <= 0) {
         return;
      }
      this.spawnAtLocation(new ItemStack(item, count));
   }

   @Override
   protected double getFairyBaseMaxHealth() {
      return getSummonMaxHealth(this.summonSpellLevel);
   }

   public static int getSummonMaxHealth(int spellLevel) {
      return BASE_MAX_HEALTH - (MAX_SUMMON_LEVEL - Mth.clamp(spellLevel, 1, MAX_SUMMON_LEVEL)) * HEALTH_PER_SUMMON_LEVEL;
   }

   public void setSummonSpellLevel(int spellLevel) {
      this.summonSpellLevel = Mth.clamp(spellLevel, 1, MAX_SUMMON_LEVEL);
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.getFairyBaseMaxHealth());
      this.setHealth(this.getMaxHealth());
   }

   @Override
   public boolean isTamingItemFor(ItemStack stack) {
      return false;
   }

   @Override
   public boolean isTemptingItemFor(ItemStack stack) {
      return this.isTame() && this.isSummonedFairy() && (stack.is(Items.CAKE) || stack.is(Items.COOKIE));
   }

   /** 没有法术界面，只能蹲下切换行动模式。 */
   @Override
   protected boolean canOpenFairyScreen() {
      return false;
   }

   /** 固定技能组的特殊妖精不能收进妖精之匣。 */
   @Override
   protected boolean canStoreInFairyBox() {
      return false;
   }

   /** 琪露诺不会参与生灵颂歌的歌唱。 */
   @Override
   public boolean canJoinLivingSong() {
      return false;
   }

   /** 琪露诺关闭弹幕攻击，只靠固定技能组的法术战斗。 */
   @Override
   public boolean canUseBarrageAttack() {
      return false;
   }

   @Override
   public boolean hasFixedSpellLoadout() {
      return true;
   }

   /** 野生的琪露诺和普通怪物一样会在远离玩家后消失；驯服后的永久保留。 */
   @Override
   public boolean removeWhenFarAway(double distanceToClosestPlayer) {
      return !this.isTame();
   }

   @Override
   public void checkDespawn() {
      if (!this.isTame() && this.level() instanceof ServerLevel serverLevel && serverLevel.getNearestPlayer(this, 128.0) == null) {
         this.discard();
         return;
      }

      super.checkDespawn();
   }

   /** 按固定技能组重建 10 个槽位：槽位的法术和模式固定，卷轴都是该法术的最高等级。 */
   private void initFixedLoadout() {
      FairyState state = this.getFairyState();
      state.setSpellSlotLayout(FIXED_SPELL_SLOTS, FIXED_COMBAT_SLOTS);

      for (int i = 0; i < FIXED_SPELL_SLOTS; i++) {
         state.setSlotMode(i, FIXED_SPELL_MODES[i]);
         ResourceLocation id = ResourceLocation.tryParse(FIXED_SPELL_IDS[i]);
         AbstractSpell spell = id == null ? null : SpellRegistry.getSpell(id);
         if (spell == null || spell == SpellRegistry.none()) {
            state.setSpell(i, ItemStack.EMPTY);
            continue;
         }

         int level = Math.max(1, spell.getMaxLevel());
         ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get());
         ISpellContainer.createScrollContainer(spell, level, scroll);
         state.setSpell(i, scroll);
      }
   }

   @Override
   public void addAdditionalSaveData(CompoundTag compound) {
      super.addAdditionalSaveData(compound);
      compound.putLong(NEXT_FROG_FREEZE_TAG, this.nextFrogFreeze);
      if (this.isSummonedFairy()) {
         compound.putInt(SUMMON_SPELL_LEVEL_TAG, this.summonSpellLevel);
      }
   }

   @Override
   public void readAdditionalSaveData(CompoundTag compound) {
      this.nextFrogFreeze = compound.getLong(NEXT_FROG_FREEZE_TAG);
      this.summonSpellLevel = this.isSummonedFairy() && compound.contains(SUMMON_SPELL_LEVEL_TAG, Tag.TAG_INT)
         ? Mth.clamp(compound.getInt(SUMMON_SPELL_LEVEL_TAG), 1, MAX_SUMMON_LEVEL)
         : MAX_SUMMON_LEVEL;
      super.readAdditionalSaveData(compound);
      // 不管存档里写的是什么，读档后都还原成固定技能组。
      this.initFixedLoadout();
   }

}
