package cn.blockforge.generated.fairyspellbook.data;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FairyAggroTest {
   private final FairyAggro aggro = new FairyAggro();
   private final UUID boss = UUID.randomUUID();
   private final UUID add = UUID.randomUUID();
   private final UUID bystander = UUID.randomUUID();

   @Test void combatOutlivesOwnerHitAndSurvivesLosingTargetReference() {
      aggro.remember(boss, 0, true);
      for (int tick = 1; tick <= 600; tick++) {
         assertTrue(aggro.isReactive(boss, tick));
         aggro.remember(boss, tick, false);
      }
      assertFalse(FairyAggro.recentHit(600, 0));
      assertEquals(boss, aggro.restore(601, id -> id, id -> aggro.isReactive(id, 601)));
      assertFalse(aggro.isReactive(bystander, 601));
   }

   @Test void deadAttackerFallsBackToBossWithoutLookingUpBystanders() {
      aggro.remember(boss, 300, true);
      aggro.remember(add, 301, true);
      aggro.remember(add, 302, false);
      assertEquals(boss, aggro.restore(303, id -> {
         assertNotEquals(bystander, id);
         return id;
      }, id -> !id.equals(add)));
      assertFalse(aggro.isReactive(add, 303));
      aggro.forget(boss);
      assertNull(aggro.restore(304, id -> fail("unexpected target"), id -> true));
   }

   @Test void switchingOffDropsAutoTargetsIncludingHistoryButKeepsActualAttackers() {
      aggro.remember(bystander, 1, false);
      aggro.remember(boss, 2, false);
      aggro.remember(boss, 3, true);
      aggro.remember(add, 4, false);
      aggro.discardAutomatic();
      assertEquals(boss, aggro.restore(5, id -> id, id -> true));
      assertTrue(aggro.isReactive(boss, 5));
      aggro.forget(boss);
      assertNull(aggro.restore(5, id -> id, id -> true));
   }

   @Test void expiredOrExplicitlyClearedHistoryCannotStartAnotherFight() {
      aggro.remember(boss, 0, true);
      aggro.remember(add, 100, true);
      assertNull(aggro.restore(201, id -> id, id -> !id.equals(add)));
      aggro.remember(boss, 202, true);
      aggro.remember(add, 203, true);
      aggro.clear();
      assertNull(aggro.restore(204, id -> id, id -> true));
   }

   @Test void temporarilyUnloadedTargetCanReturnButInvalidTargetCannot() {
      aggro.remember(boss, 0, true);
      assertNull(aggro.restore(1, id -> null, id -> true));
      assertEquals(boss, aggro.restore(2, id -> id, id -> true));
      assertNull(aggro.restore(3, id -> id, id -> false));
      assertNull(aggro.restore(4, id -> id, id -> true));
   }

   @Test void memoryIsBoundedAndRecentTargetsMoveToFront() {
      aggro.remember(boss, 0, true);
      aggro.remember(add, 1, true);
      aggro.remember(boss, 2, false);
      for (int i = 3; i < 6; i++) aggro.remember(UUID.randomUUID(), i, true);
      assertTrue(aggro.isReactive(boss, 6));
      assertFalse(aggro.isReactive(add, 6));
   }

   @Test void passiveReloadRequiresKnownCombatOrigin() {
      CompoundTag tag = new CompoundTag();
      aggro.remember(boss, 0, true);
      aggro.save(tag);
      aggro.load(tag, false);
      assertTrue(aggro.isReactive(boss, 1));
      tag.remove("AggroReactive");
      aggro.load(tag, false);
      assertNull(aggro.restore(1, id -> id, id -> true));
      aggro.load(tag, true);
      assertEquals(boss, aggro.restore(1, id -> id, id -> true));
      assertFalse(aggro.isReactive(boss, 1));
      tag.putString("AggroTarget", "bad uuid");
      aggro.load(tag, true);
      assertNull(aggro.restore(1, id -> id, id -> true));
   }

   @Test void unconfirmedThreatCanRetargetBrieflyButExpiresAfterFortyQuietTicks() {
      aggro.remember(boss, 0, true);
      aggro.markGuardTarget(boss);
      for (int tick = 1; tick <= 300; tick++) {
         assertTrue(aggro.keepGuardTarget(boss, tick % 30 == 0, false));
         aggro.remember(boss, tick, false);
      }
      assertTrue(aggro.isGuardTarget(boss));
      for (int i = 0; i < 39; i++) assertTrue(aggro.keepGuardTarget(boss, false, false));
      assertFalse(aggro.keepGuardTarget(boss, false, false));
      assertNull(aggro.restore(340, id -> id, id -> true));
   }

   @Test void guardOriginSurvivesInterruptionAndSaveButActualCombatTakesPrecedence() {
      aggro.remember(boss, 0, true);
      aggro.markGuardTarget(boss);
      aggro.remember(add, 1, true);
      aggro.forget(add);
      aggro.remember(boss, 2, false);
      CompoundTag tag = new CompoundTag();
      aggro.save(tag);
      aggro.load(tag, false);
      assertTrue(aggro.isGuardTarget(boss));
      assertTrue(aggro.keepGuardTarget(boss, false, true));
      assertFalse(aggro.isGuardTarget(boss));
      assertTrue(aggro.isReactive(boss, 3));
      aggro.markGuardTarget(boss);
      aggro.remember(boss, 4, true);
      assertFalse(aggro.isGuardTarget(boss));
      assertTrue(aggro.isReactive(boss, 5));
   }

   @Test void ownerCombatRecordsAreIndependentForEachPetAndDirection() {
      assertTrue(aggro.observeOwnerHit(1, 2, 100, false));
      assertFalse(aggro.observeOwnerHit(1, 2, 100, false));
      assertTrue(aggro.observeOwnerHit(1, 2, 100, true));
      assertFalse(aggro.observeOwnerHit(1, 2, 100, true));
      assertTrue(new FairyAggro().observeOwnerHit(1, 2, 100, false));
      assertTrue(aggro.observeOwnerHit(1, 3, 100, false));
      assertTrue(aggro.observeOwnerHit(1, 3, 101, false));
      assertTrue(aggro.observeOwnerHit(4, 3, 101, false));
      aggro.clear();
      assertTrue(aggro.observeOwnerHit(4, 3, 101, false));
   }

   @Test void ownerHitWindowAndPursuitBoundaries() {
      assertTrue(FairyAggro.recentHit(299, 100));
      assertFalse(FairyAggro.recentHit(300, 100));
      assertFalse(FairyAggro.recentHit(100, 101));
      for (int distance : new int[]{20, 21, 25, 32, 33, 40, 48}) {
         assertTrue(FairyAggro.inRange(distance * distance));
      }
      assertFalse(FairyAggro.inRange(48.1 * 48.1));
      assertTrue(FairyAggro.returnDistance(20, 15, 7) > 22);
      assertEquals(64, FairyAggro.returnDistance(64, 15, 7));
   }
}
