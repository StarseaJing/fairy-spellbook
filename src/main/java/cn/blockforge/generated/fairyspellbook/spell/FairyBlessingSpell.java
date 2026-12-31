package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.effect.FairyBlessingEffect;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import io.redspace.ironsspellbooks.config.spell_config.DefaultConfig;
import io.redspace.ironsspellbooks.config.spell_config.SpellConfigManager;
import io.redspace.ironsspellbooks.config.spell_config.SpellConfigParameter;
import io.redspace.ironsspellbooks.registries.SchoolRegistry;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.ironsspellbooks.spells.SpellcastingComponentTypes;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.cast.CastType;
import io.redspace.ironsspellbooks.spells.SpellRarity;
import io.redspace.skillcasting.util.SkillcastingUtils;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.CastEndReason;
import io.redspace.skillcasting.registry.SkillcastingComponentTypes;
import io.redspace.skillcasting.component.TargetedEntitiesData;
import io.redspace.skillcasting.skill.PlayableSound;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * 妖精祝福：自然流派的辅助法术，吟唱 1 秒后给己方目标施加持续 2 分钟的「妖精的祝福」。
 * <p>
 * 等级 1~5 的法力消耗分别是 50/60/70/80/90，冷却 45 秒；
 * 祝福提供 30%~70% 的弹射物偏转、免疫中毒/凋零/坠落伤害，每秒恢复 1 点生命。
 */
public class FairyBlessingSpell extends AbstractSpell {
   public static final int MAX_LEVEL = 5;
   public static final int CAST_TIME_TICKS = 20;
   public static final int MIN_LEVEL = 1;

   private final DefaultConfig defaultConfig;

   public FairyBlessingSpell() {
      this.defaultConfig = new DefaultConfig()
         .setMinRarity(SpellRarity.UNCOMMON)
         .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
         .setMaxLevel(MAX_LEVEL)
         .setCooldownSeconds(45.0)
         .build();
      this.baseManaCost = 50;
      this.manaCostPerLevel = 10;
      this.baseSpellPower = 1;
      this.spellPowerPerLevel = 1;
      this.castTime = CAST_TIME_TICKS;
   }

   @Override
   public DefaultConfig getDefaultConfig() {
      return this.defaultConfig;
   }

   @Override
   public CastType getCastType() {
      return CastType.LONG;
   }

   @Override
   public void buildContextComponents(CastContext context) {
      super.buildContextComponents(context);
      double multiplier = SpellConfigManager.getSpellConfigValue(this, SpellConfigParameter.MANA_MULTIPLIER);
      context.set(SpellcastingComponentTypes.MANA_COST, (int)(manaForLevel(context.getSkillLevel()) * multiplier));
   }
   /** 1~5 级的法力消耗：50/60/70/80/90。 */
   public static int manaForLevel(int level) {
      int clamped = Math.max(MIN_LEVEL, Math.min(MAX_LEVEL, level));
      return 40 + 10 * clamped;
   }

   @Override
   public List<MutableComponent> getUniqueInfo(CastContext context) {
      int spellLevel = context.getSkillLevel();
      int deflect = (int)Math.round(FairyBlessingEffect.deflectChance(spellLevel - 1) * 100.0);
      return List.of(
         Component.translatable("ui.fairy_spellbook.fairy_blessing.duration", FairyBlessingEffect.DURATION_TICKS / 20),
         Component.translatable("ui.fairy_spellbook.fairy_blessing.deflect", deflect)
      );
   }

   @Override
   public Optional<PlayableSound> provideCastStartSound(CastContext context) {
      return PlayableSound.standard(SoundEvents.ENCHANTMENT_TABLE_USE).toOpt();
   }

   @Override
   public Optional<PlayableSound> provideOnCastSound(CastContext context) {
      return PlayableSound.standard(SoundEvents.AMETHYST_BLOCK_CHIME).toOpt();
   }

   @Override
   public Vector3f getAccentColor() {
      return new Vector3f(0.42F, 0.9F, 0.42F);
   }

   @Override
   public boolean checkPreCastConditions(CastContext context) {
      if (!(context.entityOwner() instanceof LivingEntity caster) || !(context.level() instanceof ServerLevel level)) return false;
      LivingEntity preset = SkillcastingUtils.getTargetedLivingEntity(level, context);
      if (isFriendlyTarget(caster, preset)) return true;
      return !(caster instanceof TamableFairyEntity)
         && SkillcastingUtils.preCastTargetHelper(context, 64, 0.35F, true, target -> isFriendlyTarget(caster, target));
   }

   private static boolean isFriendlyTarget(LivingEntity caster, LivingEntity target) {
      if (target == null || !target.isAlive() || target.isSpectator()) {
         return false;
      }

      if (target == caster) {
         return true;
      }

      if (caster instanceof TamableFairyEntity fairy) {
         return FairyHelper.isAlly(fairy, target);
      }

      if (caster instanceof Player) {
         if (target instanceof TamableAnimal tame && tame.isTame() && caster.getUUID().equals(tame.getOwnerUUID())) {
            return true;
         }
      }

      if (caster.isAlliedTo(target)) {
         return true;
      }

      return FairyAlliance.areFriendly(caster, target);
   }

   @Override
   public void onCast(ServerLevel serverLevel, CastContext context) {
      int spellLevel = context.getSkillLevel();
      if (context.entityOwner() instanceof LivingEntity entity) {
         LivingEntity target = SkillcastingUtils.getTargetedLivingEntity(serverLevel, context);
         if (isFriendlyTarget(entity, target)) {
            int amplifier = Math.max(0, Math.min(MAX_LEVEL - 1, spellLevel - 1));
            boolean applied = target.addEffect(
               new MobEffectInstance(
                  FairySpellbook.FAIRY_BLESSING_EFFECT,
                  FairyBlessingEffect.DURATION_TICKS,
                  amplifier,
                  false,
                  // visible=false：不显示原版药水的卷曲漩涡粒子，只保留效果里自定义的十字星形绿色粒子。
                  false,
                  true
               ),
               entity
            );
            serverLevel.sendParticles(
               ParticleTypes.HAPPY_VILLAGER,
               target.getX(),
               target.getY() + target.getBbHeight() * 0.6,
               target.getZ(),
               28,
               0.45,
               0.55,
               0.45,
               0.04
            );
            serverLevel.playSound(
               null,
               target.getX(),
               target.getY(),
               target.getZ(),
               SoundEvents.AMETHYST_BLOCK_CHIME,
               SoundSource.PLAYERS,
               1.0F,
               1.1F + target.getRandom().nextFloat() * 0.2F
            );
            if (applied && target instanceof Player recipient && target != entity) {
               recipient.displayClientMessage(
                  Component.translatable("message.fairy_spellbook.blessed_by", entity.getDisplayName())
                     .withStyle(ChatFormatting.GREEN), true
               );
            }
            if (entity instanceof Player player && target != entity) {
               player.displayClientMessage(
                  Component.translatable("message.fairy_spellbook.blessed", target.getDisplayName()).withStyle(ChatFormatting.GREEN), true
               );
            }
         }
      }

   }
}
