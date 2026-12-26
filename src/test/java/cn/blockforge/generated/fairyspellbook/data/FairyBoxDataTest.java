package cn.blockforge.generated.fairyspellbook.data;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FairyBoxDataTest {
   private static CompoundTag entry(UUID id, float health, long time) {
      CompoundTag entity = new CompoundTag();
      entity.putUUID("UUID", id);
      entity.putFloat("Health", health);
      return FairyBoxData.storedEntry(entity, health, 20, time);
   }

   @Test void failedReleasePreservesOriginalDataAndOrder() {
      ListTag list = new ListTag();
      list.add(entry(UUID.randomUUID(), 4, 100));
      list.add(entry(UUID.randomUUID(), 9, 200));
      ListTag before = list.copy();
      assertNull(FairyBoxData.takeFirst(list, copy -> {
         copy.remove("Data");
         return null;
      }));
      assertEquals(before, list);
   }

   @Test void successfulReleaseConsumesExactlyOneEntry() {
      ListTag list = new ListTag();
      assertNull(FairyBoxData.takeFirst(list, ignored -> fail("empty box")));
      CompoundTag first = entry(UUID.randomUUID(), 4, 100);
      CompoundTag second = entry(UUID.randomUUID(), 9, 200);
      list.add(first);
      list.add(second);
      assertEquals(first, FairyBoxData.takeFirst(list, copy -> copy));
      assertEquals(1, list.size());
      assertSame(second, list.getCompound(0));
   }

   @Test void healingContinuesAcrossMenuEdits() {
      UUID id = UUID.randomUUID();
      CompoundTag saved = entry(id, 3, 100);
      assertEquals(5, FairyBoxData.currentHealth(saved, 140));
      float atClose = FairyBoxData.currentHealth(saved, 170);
      assertEquals(6.5f, atClose);
      assertEquals(8, FairyBoxData.currentHealth(entry(id, atClose, 170), 200));
   }

   @Test void timeRollbackCannotDamageAndHealingCannotExceedMax() {
      CompoundTag saved = entry(UUID.randomUUID(), 19, 200);
      assertEquals(19, FairyBoxData.currentHealth(saved, 0));
      assertEquals(20, FairyBoxData.currentHealth(saved, 1000));
   }

   @Test void writebackFollowsIdentityRatherThanOriginalIndex() {
      CompoundTag root = new CompoundTag();
      ListTag list = FairyBoxData.getOrCreateEntries(root);
      UUID id = UUID.randomUUID();
      list.add(entry(id, 5, 100));
      list.add(0, entry(UUID.randomUUID(), 15, 120));
      assertSame(list, FairyBoxData.getOrCreateEntries(root));
      assertEquals(1, FairyBoxData.findEntry(list, id));
      list.remove(1);
      assertEquals(-1, FairyBoxData.findEntry(list, id));
   }

   @Test void incompatibleListCannotSilentlySwallowAnEntity() {
      CompoundTag root = new CompoundTag();
      ListTag list = FairyBoxData.getOrCreateEntries(root);
      list.add(StringTag.valueOf("legacy"));
      assertNull(FairyBoxData.getOrCreateEntries(root));
      assertEquals("legacy", root.getCompound("FairyBox").getList("Fairies", 8).getString(0));
   }
}
