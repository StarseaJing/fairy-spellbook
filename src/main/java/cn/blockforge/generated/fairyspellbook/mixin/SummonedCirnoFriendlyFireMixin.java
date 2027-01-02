package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import io.redspace.skillcasting.relation.Allyship;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = Allyship.class, remap = false)
abstract class SummonedCirnoFriendlyFireMixin {
   @Inject(method = "canHurt(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$protectFairyOwner(Entity first, Entity second, CallbackInfoReturnable<Boolean> callback) {
      if (FairyAlliance.protectsPlayerFromSpell(second, first)) {
         callback.setReturnValue(false);
      }
   }
}
