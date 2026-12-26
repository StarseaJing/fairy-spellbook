package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(
   value = {Utils.class},
   remap = false
)
public class FairyPreCastTargetMixin {
   @Inject(
      method = {"preCastTargetHelper(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lio/redspace/ironsspellbooks/api/magic/MagicData;Lio/redspace/ironsspellbooks/api/spells/AbstractSpell;IFZLjava/util/function/Predicate;)Z"},
      at = {@At("HEAD")},
      cancellable = true,
      remap = false
   )
   private static void fairySpellbook$preservePresetTarget(
      Level level,
      LivingEntity caster,
      MagicData playerMagicData,
      AbstractSpell spell,
      int range,
      float aimAssist,
      boolean sendFailureMessage,
      Predicate<LivingEntity> filter,
      CallbackInfoReturnable<Boolean> cir
   ) {
      if (caster instanceof TamableFairyEntity fairy) {
         if (playerMagicData != null && playerMagicData.getAdditionalCastData() instanceof TargetEntityCastData targetData) {
            if (caster.level() instanceof ServerLevel serverLevel) {
               LivingEntity var15 = targetData.getTarget(serverLevel);
               if (!isValidPresetTarget(fairy, var15, range, filter)) {
                  return;
               }

               if (var15 instanceof ServerPlayer targetPlayer) {
                  Utils.sendTargetedNotification(targetPlayer, caster, spell);
               }

               cir.setReturnValue(true);
               return;
            }
         }
      }
   }

   private static boolean isValidPresetTarget(TamableFairyEntity fairy, LivingEntity target, int range, Predicate<LivingEntity> filter) {
      if (target != null && target != fairy && FairyHelper.isCombatAlive(target)) {
         if (target.level() == fairy.level() && EntitySelector.NO_SPECTATORS.test(target)) {
            return fairy.distanceToSqr(target) > (double)range * (double)range ? false : filter == null || filter.test(target);
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
