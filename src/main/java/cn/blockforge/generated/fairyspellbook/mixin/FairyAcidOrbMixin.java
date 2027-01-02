package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import io.redspace.ironsspellbooks.entity.spells.acid_orb.AcidOrb;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** 铁魔法 3.x 酸液球的溅射直接执行 addEffect，未调用通用友伤判定。 */
@Mixin(value = AcidOrb.class, remap = false)
abstract class FairyAcidOrbMixin {
   @Redirect(method = "onHit", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"), require = 0)
   private boolean fairySpellbook$filterSplash(LivingEntity target, MobEffectInstance effect) {
      return !FairyAlliance.protectsPlayerFromSpell(target, (AcidOrb)(Object)this) && target.addEffect(effect);
   }
}
