package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.util.SkillcastingUtils;
import java.util.function.Predicate;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = SkillcastingUtils.class, remap = false)
public class FairyPreCastTargetMixin {
   @Inject(method = "preCastTargetHelper(Lio/redspace/skillcasting/cast/CastContext;FFZLjava/util/function/Predicate;)Z",
      at = @At("HEAD"), cancellable = true)
   private static void fairySpellbook$preservePresetTarget(CastContext context, float range, float aimAssist,
      boolean sendFailureMessage, Predicate<LivingEntity> filter, CallbackInfoReturnable<Boolean> result) {
      if (!(context.entityOwner() instanceof TamableFairyEntity fairy) || !(context.level() instanceof ServerLevel level)) {
         return;
      }

      boolean passive = !fairy.getFairyState().isAutoAttackEnabled();
      LivingEntity target = SkillcastingUtils.getTargetedLivingEntity(level, context);
      if (passive && !FairyHelper.isAlly(fairy, target) && !fairy.canEngage(target)) {
         result.setReturnValue(false);
         return;
      }
      if ((!passive && target == fairy) || !FairyHelper.isCombatAlive(target) || target.level() != fairy.level()
         || !EntitySelector.NO_SPECTATORS.test(target) || fairy.distanceToSqr(target) > range * range
         || (filter != null && !filter.test(target))) {
         if (passive) result.setReturnValue(false);
         return;
      }
      if (target instanceof ServerPlayer) {
         SkillcastingUtils.sendTargetedMessage(target, fairy, context.skill().value());
      }
      result.setReturnValue(true);
   }
}
