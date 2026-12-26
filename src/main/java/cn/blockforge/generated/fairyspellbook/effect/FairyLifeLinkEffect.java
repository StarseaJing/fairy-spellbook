package cn.blockforge.generated.fairyspellbook.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 生命联结：拥有同一个主人、且都带有这个效果的女仆妖精会平均分摊彼此受到的伤害。
 * <p>
 * 效果本身只负责标记状态；伤害分摊在 {@code FairyEvents} 里处理，两个同主人妖精之间的
 * 半透明绿色光带在客户端 {@code FairyLifeLinkRenderer} 里绘制。
 */
public class FairyLifeLinkEffect extends MobEffect {
   /** 持续 1 分钟（1200 tick）。 */
   public static final int DURATION_TICKS = 1200;
   /** 效果颜色（绿色）。 */
   public static final int PARTICLE_COLOR = 0x57E389;

   public FairyLifeLinkEffect() {
      super(MobEffectCategory.BENEFICIAL, PARTICLE_COLOR);
   }
}
