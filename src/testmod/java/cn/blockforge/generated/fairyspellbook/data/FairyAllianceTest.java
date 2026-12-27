package cn.blockforge.generated.fairyspellbook.data;

import net.magicterra.stagewright.test.Scene;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class FairyAllianceTest {
   @Test void explicitTeamComparisonDoesNotRequireCallingEntityIsAlliedTo() {
      Scoreboard board = new Scoreboard();
      PlayerTeam red = new PlayerTeam(board, "red");
      PlayerTeam blue = new PlayerTeam(board, "blue");
      assertTrue(FairyAlliance.hasExplicitTeamAlliance(red, red));
      assertFalse(FairyAlliance.hasExplicitTeamAlliance(red, blue));
      assertFalse(FairyAlliance.hasExplicitTeamAlliance(red, null));
      assertFalse(FairyAlliance.hasExplicitTeamAlliance(null, null));
   }
}
