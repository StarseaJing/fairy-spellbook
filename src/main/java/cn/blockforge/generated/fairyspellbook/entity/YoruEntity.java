package cn.blockforge.generated.fairyspellbook.entity;

import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import io.redspace.ironsspellbooks.registries.AttributeRegistry;
import io.redspace.ironsspellbooks.registries.SchoolRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.damage.ISSDamageTypes;
import io.redspace.ironsspellbooks.spells.SpellDamageSource;
import io.redspace.ironsspellbooks.particle.SwirlingParticleOptions;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class YoruEntity extends SpecialFairyEntity {
   public static final String BLOOD_STEP = "irons_spellbooks:blood_step";
   public static final String ACUPUNCTURE = "irons_spellbooks:acupuncture";
   private static final int REVIVE_COOLDOWN_TICKS = 12_000;
   private static final int REVIVAL_OUTLINE_TICKS = 200;
   private static final String REVIVAL_OUTLINE_END_TAG = "YoruRevivalOutlineEnd";
   private static final EntityDataAccessor<Long> DATA_REVIVAL_OUTLINE_END =
      SynchedEntityData.defineId(YoruEntity.class, EntityDataSerializers.LONG);
   private static final String REVIVE_READY_TAG = "YoruReviveReadyAt";
   private static final AttributeModifier NIGHT_POWER = new AttributeModifier(
      ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "yoru_night_power"), 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
   );
   private static final List<String> RANGED = List.of(
      BLOOD_STEP, "irons_spellbooks:blood_slash", ACUPUNCTURE, "irons_spellbooks:blood_needles",
      "apprenticecodex:bloody_arrow", "elder_tales:penetrating_blood", "irons_spellbooks:fire_arrow",
      "discerning_the_eldritch:libras_judgement", "discerning_the_eldritch:soul_set_ablaze"
   );
   private static final List<String> MELEE = List.of(
      "discerning_the_eldritch:vein_ripper", "irons_spellbooks:heat_surge"
   );
   private static final List<String> SELF_BUFF = List.of("irons_spellbooks:abyssal_shroud", "irons_spellbooks:heartstop");
   private static final List<String> SELF_HEAL = List.of("irons_spellbooks:heal");
   private static final List<String> HEAL = List.of("irons_spellbooks:blessing_of_life");

   private static final double NOTICE_RANGE = 32.0;
   // 同一主人可以有多只夜，只在实际切换时提醒一次。此表仅由服务端线程访问。
   private static final Map<Player, PhaseNotice> LAST_NOTICES = new WeakHashMap<>();
   private record PhaseNotice(long tick, boolean night) {}

   private long reviveReadyAt;
   private Boolean previousNight;

   public YoruEntity(EntityType<? extends TamableAnimal> type, Level level) {
      super(type, level);
      this.initializeLoadout(false, RANGED, MELEE, SELF_BUFF, SELF_HEAL, HEAL);
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_REVIVAL_OUTLINE_END, 0L);
   }

   private boolean hasRevivalOutline() {
      return this.isAlive() && this.level().getGameTime() < this.entityData.get(DATA_REVIVAL_OUTLINE_END);
   }

   @Override
   public boolean isCurrentlyGlowing() {
      return (this.level().isClientSide && this.hasRevivalOutline()) || super.isCurrentlyGlowing();
   }

   @Override
   public int getTeamColor() {
      return this.hasRevivalOutline() ? 0xFF0000 : super.getTeamColor();
   }

   public static AttributeSupplier.Builder createAttributes() {
      return SpecialFairyEntity.createAttributes()
         .add(AttributeRegistry.BLOOD_SPELL_POWER, 1.5)
         .add(AttributeRegistry.BLOOD_MAGIC_RESIST, 1.5);
   }

   @Override
   public int[] getCustomMultiCastConfig(String spellId, int spellLevel) {
      if (BLOOD_STEP.equals(spellId)) {
         return new int[]{1, 2, 5};
      }
      if (usesNightBurst(spellId)) {
         return this.isNighttime() ? new int[]{2, 3, 5} : new int[]{1, 1, 5};
      }
      return super.getCustomMultiCastConfig(spellId, spellLevel);
   }

   @Override
   public int getSpellCastIntervalTicks() {
      return this.isNighttime() ? 5 : 15;
   }

   private static boolean usesNightBurst(String spellId) {
      return "irons_spellbooks:blood_slash".equals(spellId) || "irons_spellbooks:blood_needles".equals(spellId);
   }

   private void updatePhase(ServerLevel level, boolean night) {
      // 首次加载只同步状态。跨越清晨的未完成连发按正常中断流程结算冷却。
      if (!night) {
         FairyState state = this.getFairyState();
         var session = state.getMultiCast();
         if (session != null && usesNightBurst(session.getSpellData().getSpell().getSkillId().toString())) {
            FairySpellCaster.interruptMultiCast(this, state, level.getGameTime());
         }
      }

      Boolean previous = this.previousNight;
      this.previousNight = night;
      if (previous == null || previous == night || !this.isTame()
         || !(this.getOwner() instanceof Player owner) || !owner.isAlive() || owner.level() != level
         || this.distanceToSqr(owner) > NOTICE_RANGE * NOTICE_RANGE) return;

      PhaseNotice current = new PhaseNotice(level.getGameTime(), night);
      if (current.equals(LAST_NOTICES.put(owner, current))) return;
      String key = night ? "message.fairy_spellbook.yoru_night" : "message.fairy_spellbook.yoru_day";
      owner.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.RED), true);
   }

   private boolean isNighttime() {
      long time = Math.floorMod(this.level().getDayTime(), 24_000L);
      return time >= 13_000 && time <= 23_000;
   }

   @Override
   public void tick() {
      boolean night = this.isNighttime();
      if (this.level() instanceof ServerLevel level && this.isAlive()) {
         this.updatePhase(level, night);
         var power = this.getAttribute(AttributeRegistry.SPELL_POWER);
         if (power != null) {
            boolean boosted = power.getModifier(NIGHT_POWER.id()) != null;
            if (night && !boosted) {
               power.addTransientModifier(NIGHT_POWER);
            } else if (!night && boosted) {
               power.removeModifier(NIGHT_POWER.id());
            }
         }
      }

      super.tick();
      if (!this.level().isClientSide && this.isAlive() && this.tickCount % 20 == 0 && this.getHealth() < this.getMaxHealth()) {
         this.setHealth(this.getHealth() + (night ? 10.0F : 2.0F));
      }
   }

   @Override
   public void die(DamageSource source) {
      if (this.level() instanceof ServerLevel level && !this.dead && !this.isRemoved()
         && level.getGameTime() >= this.reviveReadyAt && !isHolyDamage(source)) {
         this.reviveReadyAt = level.getGameTime() + REVIVE_COOLDOWN_TICKS;
         this.setHealth(this.isNighttime() ? this.getMaxHealth() : this.getMaxHealth() * 0.5F);
         this.entityData.set(DATA_REVIVAL_OUTLINE_END, level.getGameTime() + REVIVAL_OUTLINE_TICKS);
         FairyState state = this.getFairyState();
         FairySpellCaster.interruptContinuousCast(this, state, level.getGameTime());
         FairySpellCaster.interruptMultiCast(this, state, level.getGameTime());
         MagicManager.spawnParticles(level, new SwirlingParticleOptions(
            ParticleHelper.BLOOD, new Vec3(0, 1, 0), new Vec3(1, 0, 0), new Vec3(0, 0, 5), new Vec3(0.25, 0.25, 2)
         ), this.getX(), this.getY() + 1, this.getZ(), 35, 0, 0.2, 0, 0.1, false);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), SoundRegistry.SOULCALLER_TOLL_SUCCESS.get(),
            SoundSource.NEUTRAL, 1.0F, 1.0F);
         return;
      }
      super.die(source);
   }

   public static boolean isHolyDamage(DamageSource source) {
      if (source instanceof SpellDamageSource spellDamage) {
         return SchoolRegistry.HOLY_RESOURCE.equals(spellDamage.spell().getSchoolType().getId());
      }
      return source.is(ISSDamageTypes.HOLY_MAGIC);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag tag) {
      super.addAdditionalSaveData(tag);
      tag.putLong(REVIVE_READY_TAG, this.reviveReadyAt);
      if (this.hasRevivalOutline()) {
         tag.putLong(REVIVAL_OUTLINE_END_TAG, this.entityData.get(DATA_REVIVAL_OUTLINE_END));
      }
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.previousNight = null;
      this.reviveReadyAt = tag.getLong(REVIVE_READY_TAG);
      this.entityData.set(DATA_REVIVAL_OUTLINE_END, tag.getLong(REVIVAL_OUTLINE_END_TAG));
      this.initializeLoadout(false, RANGED, MELEE, SELF_BUFF, SELF_HEAL, HEAL);
   }
}
