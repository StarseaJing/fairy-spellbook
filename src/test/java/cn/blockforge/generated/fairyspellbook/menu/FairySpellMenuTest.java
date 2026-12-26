package cn.blockforge.generated.fairyspellbook.menu;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class FairySpellMenuTest {
   @Test void nameTagCanBeLongerThanMenuField() {
      String prefix = "妖".repeat(32);
      assertEquals(prefix, FairySpellMenu.limitName(prefix + "精"));
      assertEquals("小妖精", FairySpellMenu.limitName("小妖精"));
   }

   @Test void nameBoundaryDoesNotSplitSurrogatePair() {
      String prefix = "a".repeat(31);
      assertEquals(prefix, FairySpellMenu.limitName(prefix + "🌲"));
   }
}
