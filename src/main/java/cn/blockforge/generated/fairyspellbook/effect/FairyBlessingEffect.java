package cn.blockforge.generated.fairyspellbook.effect;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * 妖精的祝福：2 分钟内偏转一定概率的弹射物，免疫中毒、凋零和坠落伤害，并且每秒恢复 1 点生命。
 * <p>
 * 等级由效果等级（amplifier）决定：1 级 30% 偏转，之后每级 +10%，5 级 70%。
 */
public class FairyBlessingEffect extends MobEffect {
   /** 持续 2 分钟（2400 tick）。 */
   public static final int DURATION_TICKS = 2400;
   /** 粒子颜色（绿色）。 */
   public static final int PARTICLE_COLOR = 0x6BE36B;

   public FairyBlessingEffect() {
      super(MobEffectCategory.BENEFICIAL, PARTICLE_COLOR);
   }

   /** 每 tick 都需要处理：解毒、清坠落距离、回血倒计时和绿色粒子。 */
   @Override
   public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
      return true;
   }

   @Override
   public boolean applyEffectTick(LivingEntity entity, int amplifier) {
      if (!(entity.level() instanceof ServerLevel serverLevel)) {
         return false;
      }

      // 免疫中毒和凋零：把身上已有的中毒、凋零清掉。
      if (entity.hasEffect(net.minecraft.world.effect.MobEffects.POISON)) {
         entity.removeEffect(net.minecraft.world.effect.MobEffects.POISON);
      }

      if (entity.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)) {
         entity.removeEffect(net.minecraft.world.effect.MobEffects.WITHER);
      }

      // 免疫坠落伤害：持续清空坠落距离。
      entity.resetFallDistance();

      // 每秒恢复 1 点生命（2 点血 = 1 颗心）。
      if (entity.tickCount % 20 == 0 && entity.getHealth() < entity.getMaxHealth()) {
         entity.heal(1.0F);
      }

      // 绿色粒子效果。
      if ((entity.tickCount + entity.getId()) % 5 == 0) {
         serverLevel.sendParticles(
            ParticleTypes.HAPPY_VILLAGER,
            entity.getX() + (entity.getRandom().nextDouble() - 0.5) * 0.6,
            entity.getY() + 0.5 + entity.getRandom().nextDouble() * entity.getBbHeight() * 0.7,
            entity.getZ() + (entity.getRandom().nextDouble() - 0.5) * 0.6,
            1,
            0.0,
            0.0,
            0.0,
            0.0
         );
      }
      return true;
   }

   /** 弹射物偏转到目标身上的概率：1 级 30%，每级 +10%，最高 70%。 */
   public static double deflectChance(int amplifier) {
      int level = Math.max(1, Math.min(5, amplifier + 1));
      return 0.2 + 0.1 * level;
   }
}
