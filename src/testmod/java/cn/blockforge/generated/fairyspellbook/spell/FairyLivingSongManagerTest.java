package cn.blockforge.generated.fairyspellbook.spell;

import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Scene("fairy_spellbook")
class FairyLivingSongManagerTest {
   @Test void expiredNightVisionNeverBecomesInfinite() {
      assertEquals(0, FairyLivingSongManager.remainingNightVision(100, 101));
      assertEquals(0, FairyLivingSongManager.remainingNightVision(100, 100));
   }

   @Test void restoresUnexpiredAndInfiniteEffects() {
      assertEquals(75, FairyLivingSongManager.remainingNightVision(100, 25));
      assertEquals(-1, FairyLivingSongManager.remainingNightVision(-1, 50));
   }

   private static AttributeInstance attribute(double base) {
      return new AttributeInstance(Holder.direct(new RangedAttribute("test.song", base, 0, 100)), ignored -> {});
   }

   @Test void songScalesManaMultiplicativelyAndCooldownAdditivelyWithoutStacking() {
      AttributeInstance mana = attribute(1.5), cooldown = attribute(1.2);
      for (int i = 0; i < 2; i++) {
         FairyLivingSongManager.updateSpellAttributes(mana, cooldown, 2, 3);
         assertEquals(3.3, mana.getValue(), 1e-9);
         assertEquals(1.5, cooldown.getValue(), 1e-9);
         assertEquals(1, mana.getModifiers().size());
         assertEquals(1, cooldown.getModifiers().size());
      }
      FairyLivingSongManager.updateSpellAttributes(mana, cooldown, 2, 1);
      assertEquals(2.1, mana.getValue(), 1e-9);
      assertEquals(1.3, cooldown.getValue(), 1e-9);
      FairyLivingSongManager.updateSpellAttributes(mana, cooldown, 2, 0);
      assertEquals(1.5, mana.getValue());
      assertEquals(1.2, cooldown.getValue());
   }

   @Test void partialAttributeSetsStillReceiveAndRemoveTheirBonus() {
      AttributeInstance mana = attribute(1), cooldown = attribute(1);
      FairyLivingSongManager.updateSpellAttributes(mana, null, 1, 1);
      FairyLivingSongManager.updateSpellAttributes(null, cooldown, 3, 2);
      assertEquals(1.3, mana.getValue(), 1e-9);
      assertEquals(1.3, cooldown.getValue(), 1e-9);
      FairyLivingSongManager.updateSpellAttributes(mana, null, 1, 0);
      FairyLivingSongManager.updateSpellAttributes(null, cooldown, 3, 0);
      assertEquals(1, mana.getValue());
      assertEquals(1, cooldown.getValue());
   }
}
