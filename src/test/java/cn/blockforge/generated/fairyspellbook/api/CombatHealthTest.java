package cn.blockforge.generated.fairyspellbook.api;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatHealthTest {
   private record Health(float combatHealth, float combatMaxHealth) implements CombatHealth {}

   @Test void customHealthAndMissingTargets() {
      assertEquals(0.25F, new Health(3, 12).combatRatio());
      assertEquals(1.0F, new Health(0, 0).combatRatio());
      assertEquals(1.0F, CombatHealth.ratio(null));
      assertFalse(CombatHealth.isAlive(null));
   }
}
