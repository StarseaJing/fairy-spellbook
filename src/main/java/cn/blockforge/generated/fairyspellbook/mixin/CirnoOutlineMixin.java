package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import io.redspace.skillcasting.summon.SummonHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class CirnoOutlineMixin {
   @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
   private void fairySpellbook$hideCirnoSummonOutline(Entity entity, CallbackInfoReturnable<Boolean> callback) {
      if (entity instanceof CirnoEntity cirno && cirno.isSummonedFairy() && SummonHelper.isSummon(cirno)) {
         callback.setReturnValue(false);
      }
   }
}
