package cn.blockforge.generated.fairyspellbook.mixin;

import org.junit.jupiter.api.Test;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import static org.junit.jupiter.api.Assertions.*;

class LivingSongSelectionTest {
   @Test void onlyOurPlayerOnlySongShortCircuitsSelection() throws ReflectiveOperationException {
      var filter = LivingSongSelectionMixin.class.getDeclaredMethod("fairySpellbook$skipPlayerOnlySong",
         String.class, CallbackInfoReturnable.class);
      filter.setAccessible(true);
      for (String id : new String[]{"fairy_spellbook:living_song", "other:living_song", null,
         "fairy_spellbook:fairy_feast", "fairy_spellbook:ice_fairy", "fairy_spellbook:fairy_blessing",
         "fairy_spellbook:life_link", "fairy_spellbook:perfect_freeze"}) {
         var result = new CallbackInfoReturnable<Boolean>("isSpellBlacklisted", true);
         filter.invoke(null, id, result);
         assertEquals("fairy_spellbook:living_song".equals(id), result.isCancelled(), id);
         if (result.isCancelled()) assertTrue(result.getReturnValueZ());
      }
   }
}
