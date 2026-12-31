package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import io.redspace.skillcasting.relation.Allyship;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Allyship.class, remap = false)
abstract class SummonedCirnoFriendlyFireMixin {
   @Inject(method = "canHurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$protectCirnoAllies(Entity first, Entity second, CallbackInfoReturnable<Boolean> callback) {
      if (fairySpellbook$isProtectedPlayer(second, first)) {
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
