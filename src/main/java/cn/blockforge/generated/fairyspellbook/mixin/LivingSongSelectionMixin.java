package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongSpell;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.skillcasting.container.SkillSlot;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 可选的选法优化：跳过玩家专属法术，不占用女仆的尝试次数。施法权限仍由法术自身检查。 */
@Pseudo
@Mixin(targets = "com.github.yimeng261.maidspell.spell.providers.IronsSpellbooksProvider", remap = false)
abstract class LivingSongSelectionMixin {
   @Inject(method = "collectSpellFromSingleSpellBook", at = @At("RETURN"), cancellable = true, require = 0, remap = false)
   private void fairySpellbook$skipPlayerOnlySong(ItemStack book, EntityMaid maid, CallbackInfoReturnable<List<?>> result) {
      var slots = result.getReturnValue();
      if (slots.stream().anyMatch(slot -> slot instanceof SkillSlot skill && fairySpellbook$isPlayerOnlySong(skill.getSkill().getSkillId().toString()))) {
         result.setReturnValue(new java.util.ArrayList<>(slots.stream()
            .filter(slot -> !(slot instanceof SkillSlot skill && fairySpellbook$isPlayerOnlySong(skill.getSkill().getSkillId().toString()))).toList()));
      }
   }

   @Unique
   private static boolean fairySpellbook$isPlayerOnlySong(String spellId) {
      return (FairySpellbook.MOD_ID + ":" + FairyLivingSongSpell.NAME).equals(spellId);
   }
}
