package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DamageSources.class, remap = false)
abstract class SummonedCirnoFriendlyFireMixin {
   @Inject(method = "isFriendlyFireBetween", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$protectCirnoAllies(Entity first, Entity second, CallbackInfoReturnable<Boolean> callback) {
      if (fairySpellbook$isProtectedPlayer(first, second) || fairySpellbook$isProtectedPlayer(second, first)) {
         callback.setReturnValue(true);
      }
   }

   @Inject(method = "applyDamage", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$blockCirnoDamage(Entity target, float amount, DamageSource source, CallbackInfoReturnable<Boolean> callback) {
      if (fairySpellbook$isProtectedPlayer(target, source.getEntity())
         || fairySpellbook$isProtectedPlayer(target, source.getDirectEntity())) {
         callback.setReturnValue(false);
      }
   }

   @Unique
   private static boolean fairySpellbook$isProtectedPlayer(Entity target, Entity attacker) {
      if (!(target instanceof Player)) {
         return false;
      }
      Entity caster = attacker instanceof Projectile projectile ? projectile.getOwner() : attacker;
      return caster instanceof SummonedCirnoEntity && FairyAlliance.areFriendly(caster, target);
   }
}
