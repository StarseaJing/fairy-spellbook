package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DamageSources.class, remap = false)
abstract class SummonedCirnoFriendlyFireMixin {
   @Inject(method = "isFriendlyFireBetween", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$protectFairyOwner(Entity first, Entity second, CallbackInfoReturnable<Boolean> callback) {
      // 3.x 的焰涌、霜冻波等把受术者放在第一位，另一些法术会反过来传。
      if (FairyAlliance.protectsPlayerFromSpell(first, second) || FairyAlliance.protectsPlayerFromSpell(second, first)) {
         callback.setReturnValue(true);
      }
   }

   @Inject(method = "applyDamage", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$blockFairyDamage(Entity target, float amount, DamageSource source, CallbackInfoReturnable<Boolean> callback) {
      if (FairyAlliance.protectsPlayerFromSpell(target, source.getEntity())
         || FairyAlliance.protectsPlayerFromSpell(target, source.getDirectEntity())) {
         callback.setReturnValue(false);
      }
   }
}
