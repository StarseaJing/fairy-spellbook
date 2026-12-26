package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import io.redspace.ironsspellbooks.player.ClientMagicData;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
abstract class CirnoOutlineMixin {
   @Inject(method = {"shouldEntityAppearGlowing", "m_91314_"}, at = @At("HEAD"), cancellable = true, remap = false)
   private void fairySpellbook$hideCirnoSummonOutline(Entity entity, CallbackInfoReturnable<Boolean> callback) {
      if (entity instanceof CirnoEntity cirno && cirno.isSummonedFairy() && ClientMagicData.getActiveSummons().contains(cirno.getUUID())) {
         callback.setReturnValue(false);
      }
   }
}
