package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.effect.FairyIceTomb;
import cn.blockforge.generated.fairyspellbook.effect.FrostVulnerabilityEffect;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.icicle.IcicleProjectile;
import io.redspace.ironsspellbooks.network.particles.ShockwaveParticlesPacket;
import io.redspace.ironsspellbooks.particle.BlastwaveParticleOptions;
import io.redspace.ironsspellbooks.registries.ParticleRegistry;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.ironsspellbooks.setup.PacketDistributor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(modid = FairySpellbook.MOD_ID)
public class PerfectFreezeSpell extends AbstractSpell {
   public static final String NAME = "perfect_freeze";
   private static final ResourceLocation SPELL_ID = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, NAME);
   private static final int MAX_LEVEL = 3;
   private static final int RADIUS = 20;
   private static final int WAVE_BURSTS = 3;
   private static final int WAVE_INTERVAL_TICKS = 4;
   private static final int SNOWFLAKE_LAYERS = 2;
   private static final double WAVE_VIEW_DISTANCE = 64.0;
   private static final int VULNERABILITY_TICKS = 600;
   private static final int ICICLE_COUNT = 30;
   private static final int ICICLE_SPRAY_TICKS = 20;
   private static final int ICICLE_DIRECTION_STRIDE = 7;
   private static final double GOLDEN_ANGLE = Math.PI * (3.0 - Math.sqrt(5.0));
   private static final float ICICLE_DAMAGE = 5.0F;
   private static final Map<ServerLevel, List<FreezeRelease>> ACTIVE_RELEASES = new HashMap<>();
   private final DefaultConfig defaultConfig = new DefaultConfig()
      .setMinRarity(SpellRarity.EPIC)
      .setSchoolResource(SchoolRegistry.ICE_RESOURCE)
      .setMaxLevel(MAX_LEVEL)
      .setCooldownSeconds(60.0)
      .setAllowCrafting(false)
      .build();

   public PerfectFreezeSpell() {
      this.castTime = 60;
      this.baseManaCost = 100;
      this.manaCostPerLevel = 25;
      this.baseSpellPower = 15;
      this.spellPowerPerLevel = 5;
   }

   @Override
   public ResourceLocation getSpellResource() {
      return SPELL_ID;
   }

   @Override
   public DefaultConfig getDefaultConfig() {
      return this.defaultConfig;
   }

   @Override
   public boolean allowCrafting() {
      return false;
   }

   @Override
   public SpellRarity getRarity(int spellLevel) {
      return spellLevel <= 1 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
   }

   @Override
   public int getMinLevelForRarity(SpellRarity rarity) {
      return switch (rarity) {
         case EPIC -> 1;
         case LEGENDARY -> 2;
         default -> 0;
      };
   }

   @Override
   public CastType getCastType() {
      return CastType.LONG;
   }

   @Override
   public AnimationHolder getCastStartAnimation() {
      return SpellAnimations.CHARGE_ANIMATION;
   }

   @Override
   public AnimationHolder getCastFinishAnimation() {
      return SpellAnimations.ANIMATION_LONG_CAST_FINISH;
   }

   @Override
   public Optional<SoundEvent> getCastStartSound() {
      return Optional.of(SoundRegistry.ICE_BLOCK_CAST.get());
   }

   @Override
   public Optional<SoundEvent> getCastFinishSound() {
      return Optional.of(SoundRegistry.ICE_BLOCK_IMPACT.get());
   }

   @Override
   public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
      return List.of(
         Component.translatable("ui.fairy_spellbook.perfect_freeze.damage", this.getSpellPower(spellLevel, caster)),
         Component.translatable("ui.fairy_spellbook.perfect_freeze.radius", RADIUS),
         Component.translatable("ui.fairy_spellbook.perfect_freeze.resistance", FrostVulnerabilityEffect.reductionPercent(spellLevel - 1), VULNERABILITY_TICKS / 20)
      );
   }

   public boolean canCirnoCast(CirnoEntity cirno, @Nullable LivingEntity target) {
      return FairyHelper.isCombatAlive(target)
         && cirno.distanceToSqr(target) <= RADIUS * RADIUS && canAffect(cirno, target);
   }

   @Override
   public boolean shouldAIStopCasting(int spellLevel, Mob caster, LivingEntity target) {
      if (caster instanceof EntityMaid) {
         return !FairyHelper.isCombatAlive(target) || caster.distanceToSqr(target) > RADIUS * RADIUS || !canAffect(caster, target);
      }
      return super.shouldAIStopCasting(spellLevel, caster, target);
   }

   @Override
   public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      return this.meetsCirnoConditions(level, caster, magicData) && super.checkPreCastConditions(level, spellLevel, caster, magicData);
   }

   @Override
   public void onServerPreCast(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      super.onServerPreCast(level, spellLevel, caster, magicData);
      if (caster instanceof CirnoEntity cirno) {
         cirno.playPerfectFreezeVoice();
      }
   }

   private boolean meetsCirnoConditions(Level level, LivingEntity caster, MagicData magicData) {
      if (caster instanceof CirnoEntity cirno && level instanceof ServerLevel serverLevel) {
         LivingEntity target = magicData.getAdditionalCastData() instanceof TargetEntityCastData targetData ? targetData.getTarget(serverLevel) : null;
         return this.canCirnoCast(cirno, target);
      }
      return true;
   }

   @Override
   public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource castSource, MagicData magicData) {
      if (!(level instanceof ServerLevel serverLevel) || !this.meetsCirnoConditions(level, caster, magicData)) {
         return;
      }
      Vec3 center = caster.position();
      long now = serverLevel.getGameTime();
      FreezeRelease release = new FreezeRelease(caster, center.add(0.0, 0.165, 0.0), now,
         new BlastwaveParticleOptions(this.getTargetingColor(), RADIUS));
      release.tick(serverLevel, now);
      ACTIVE_RELEASES.computeIfAbsent(serverLevel, key -> new ArrayList<>()).add(release);

      float damage = this.getSpellPower(spellLevel, caster);
      int amplifier = Mth.clamp(spellLevel, 1, MAX_LEVEL) - 1;
      for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, caster.getBoundingBox().inflate(RADIUS),
         candidate -> candidate.distanceToSqr(center) <= RADIUS * RADIUS && FairyHelper.isCombatAlive(candidate) && canAffect(caster, candidate))) {
         if (DamageSources.applyDamage(target, damage, this.getDamageSource(caster).indirect()) && FairyHelper.isCombatAlive(target)) {
            target.addEffect(new MobEffectInstance(FairySpellbook.FROST_VULNERABILITY_EFFECT.get(), VULNERABILITY_TICKS, amplifier), caster);
            FairyIceTomb.freeze(serverLevel, target, true);
         }
      }
   }

   private static void spawnFrostwave(ServerLevel level, Vec3 origin, BlastwaveParticleOptions ring, SoundSource soundSource) {
      level.playSound(null, origin.x, origin.y, origin.z, SoundRegistry.ICE_BLOCK_IMPACT.get(), soundSource, 2.0F,
         0.9F + level.getRandom().nextFloat() * 0.2F);
      ShockwaveParticlesPacket snowflakes = new ShockwaveParticlesPacket(origin, RADIUS, ParticleRegistry.SNOWFLAKE_PARTICLE.get());
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(origin) <= WAVE_VIEW_DISTANCE * WAVE_VIEW_DISTANCE) {
            level.sendParticles(player, ring, true, origin.x, origin.y, origin.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (int layer = 0; layer < SNOWFLAKE_LAYERS; layer++) {
               PacketDistributor.sendToPlayer(player, snowflakes);
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLevelTick(TickEvent.LevelTickEvent event) {
      if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
         return;
      }
      List<FreezeRelease> releases = ACTIVE_RELEASES.get(level);
      if (releases != null) {
         long now = level.getGameTime();
         releases.removeIf(release -> release.tick(level, now));
         if (releases.isEmpty()) {
            ACTIVE_RELEASES.remove(level);
         }
      }
   }

   @SubscribeEvent
   public static void onLevelUnload(LevelEvent.Unload event) {
      if (event.getLevel() instanceof ServerLevel level) {
         ACTIVE_RELEASES.remove(level);
      }
   }

   private static boolean canAffect(LivingEntity caster, LivingEntity target) {
      return target != caster && FairyHelper.isAttackableTarget(target) && !DamageSources.isFriendlyFireBetween(caster, target)
         && !FairyAlliance.areFriendly(caster, target)
         && (!(caster instanceof TamableFairyEntity fairy) || !FairyHelper.isAlly(fairy, target));
   }

   private static void spawnIcicle(ServerLevel level, LivingEntity caster, Vec3 origin, double offset, int shot) {
      int directionIndex = shot * ICICLE_DIRECTION_STRIDE % ICICLE_COUNT;
      double height = 1.0 - 2.0 * (directionIndex + 0.5) / ICICLE_COUNT;
      double horizontal = Math.sqrt(1.0 - height * height);
      double angle = offset + directionIndex * GOLDEN_ANGLE;
      Vec3 direction = new Vec3(horizontal * Math.cos(angle), height, horizontal * Math.sin(angle));
      IcicleProjectile icicle = new IcicleProjectile(level, caster);
      icicle.setPos(origin);
      icicle.setNoGravity(true);
      icicle.setDamage(ICICLE_DAMAGE);
      icicle.shoot(direction);
      level.addFreshEntity(icicle);
   }

   private static final class FreezeRelease {
      private final LivingEntity caster;
      private final Vec3 waveOrigin;
      private final long releaseTick;
      private final BlastwaveParticleOptions ring;
      private final SoundSource soundSource;
      private final double offset;
      private int wavesEmitted;
      private int iciclesEmitted;

      private FreezeRelease(LivingEntity caster, Vec3 waveOrigin, long releaseTick, BlastwaveParticleOptions ring) {
         this.caster = caster;
         this.waveOrigin = waveOrigin;
         this.releaseTick = releaseTick;
         this.ring = ring;
         this.soundSource = caster.getSoundSource();
         this.offset = caster.getRandom().nextDouble() * Math.PI * 2.0;
      }

      private boolean tick(ServerLevel level, long now) {
         long elapsed = now - this.releaseTick;
         while (this.wavesEmitted < WAVE_BURSTS && elapsed >= this.wavesEmitted * WAVE_INTERVAL_TICKS) {
            spawnFrostwave(level, this.waveOrigin, this.ring, this.soundSource);
            this.wavesEmitted++;
         }
         if (!this.caster.isAlive() || this.caster.level() != level) {
            this.iciclesEmitted = ICICLE_COUNT;
         }
         int iciclesDue = (int)Math.min(elapsed + 1, ICICLE_SPRAY_TICKS) * ICICLE_COUNT / ICICLE_SPRAY_TICKS;
         if (this.iciclesEmitted < iciclesDue) {
            Vec3 origin = this.caster.getBoundingBox().getCenter();
            while (this.iciclesEmitted < iciclesDue) {
               spawnIcicle(level, this.caster, origin, this.offset, this.iciclesEmitted);
               this.iciclesEmitted++;
            }
         }
         return this.wavesEmitted == WAVE_BURSTS && this.iciclesEmitted == ICICLE_COUNT;
      }
   }
}
