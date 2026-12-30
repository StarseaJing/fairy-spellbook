package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.effect.FairyIceTomb;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import io.redspace.ironsspellbooks.damage.DamageSources;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = IceTombEntity.class, remap = false)
abstract class FairyIceTombMixin {
   @Inject(method = {"hurt", "m_6469_"}, at = @At("HEAD"), cancellable = true)
   private void fairySpellbook$protectTomb(DamageSource source, float amount, CallbackInfoReturnable<Boolean> callback) {
      if (!this.fairySpellbook$hasFlag(FairyIceTomb.PROTECTED_TAG)) {
         return;
      }

      IceTombEntity tomb = (IceTombEntity)(Object)this;
      boolean hitPassenger = !tomb.level().isClientSide
         && FairyIceTomb.allowsPassengerDamage(tomb)
         && source.getDirectEntity() != null
         && !source.is(DamageTypeTags.IS_EXPLOSION)
         && tomb.getFirstPassenger() instanceof LivingEntity passenger
         && !tomb.isPassengerOfSameVehicle(source.getDirectEntity())
         && !DamageSources.isFriendlyFireBetween(source.getEntity(), passenger)
         && passenger.hurt(source, amount);
      callback.setReturnValue(hitPassenger);
   }

   @Inject(method = "onAntiMagic", at = @At("HEAD"), cancellable = true)
   private void fairySpellbook$protectTombFromDispel(MagicData magicData, CallbackInfo callback) {
      if (this.fairySpellbook$hasFlag(FairyIceTomb.PROTECTED_TAG)) {
         callback.cancel();
      }
   }

   @Inject(method = "doNegativeEffects", at = @At("HEAD"), cancellable = true)
   private void fairySpellbook$keepFrogSafe(Entity target, CallbackInfo callback) {
      if (this.fairySpellbook$hasFlag(FairyIceTomb.HARMLESS_TAG)) {
         callback.cancel();
      }
   }

   @Unique
   private boolean fairySpellbook$hasFlag(String flag) {
      return ((IceTombEntity)(Object)this).getPersistentData().getBoolean(flag);
   }
}
