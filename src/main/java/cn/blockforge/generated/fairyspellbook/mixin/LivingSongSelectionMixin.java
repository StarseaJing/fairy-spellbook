package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongSpell;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 可选的选法优化：跳过玩家专属法术，不占用女仆的尝试次数。施法权限仍由法术自身检查。 */
@Pseudo
@Mixin(targets = "com.github.yimeng261.maidspell.spell.providers.IronsSpellbooksProvider", remap = false)
abstract class LivingSongSelectionMixin {
   @Inject(method = "isSpellBlacklisted(Ljava/lang/String;)Z", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
   private static void fairySpellbook$skipPlayerOnlySong(String spellId, CallbackInfoReturnable<Boolean> result) {
      if ((FairySpellbook.MOD_ID + ":" + FairyLivingSongSpell.NAME).equals(spellId)) result.setReturnValue(true);
   }
}
