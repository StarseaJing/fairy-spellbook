package cn.blockforge.generated.fairyspellbook.config;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SpellBlacklistTest {
   @Test void defaultAndEmptyList() {
      assertTrue(FairyConfig.isBlacklisted("irons_spellbooks:spectral_hammer"));
      assertFalse(FairyConfig.isBlacklisted("irons_spellbooks:heal"));
      assertFalse(SpellBlacklist.compile(List.of()).matches("irons_spellbooks:spectral_hammer"));
   }

   @Test void matchesFullIdsAndWholePatterns() {
      SpellBlacklist rules = SpellBlacklist.compile(List.of("  addon:arrow  ", "regex:ice:(beam|wave)", ""));
      assertTrue(rules.matches("addon:arrow"));
      assertFalse(rules.matches("addon:arrow_rain"));
      assertTrue(rules.matches("ice:wave"));
      assertFalse(rules.matches("ice:wave2"));
      assertFalse(rules.matches(null));
   }

   @Test void invalidRegexDoesNotDiscardOtherRules() {
      SpellBlacklist rules = SpellBlacklist.compile(List.of("regex:[", "test:bolt", "regex:test:ice.*"));
      assertTrue(rules.matches("test:bolt"));
      assertTrue(rules.matches("test:ice_shard"));
      assertFalse(rules.matches("test:heal"));
   }
}
