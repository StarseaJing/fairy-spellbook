package cn.blockforge.generated.fairyspellbook.entity;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;

public final class LunaEntity extends SpecialFairyEntity {
   private static final String ELDRITCH_BLAST = "irons_spellbooks:eldritch_blast";
   private static final String HEAL_SPELL = "irons_spellbooks:heal";
   private static final List<String> RANGED = List.of(
      "apprenticecodex:lightning_arrow", ELDRITCH_BLAST, "irons_spellbooks:teleport",
      "irons_spellbooks:blood_step", "irons_spellbooks:lightning_bolt", "peyroscythe:black_fireball",
      "irons_spellbooks:counterspell"
   );
   private static final List<String> MELEE = List.of(
      "apprenticecodex:moon_light", "apprenticecodex:shiden", "apprenticecodex:slash_blade"
   );
   private static final List<String> SELF_BUFF = List.of(
      "irons_spellbooks:abyssal_shroud", "irons_spellbooks:charge", "irons_spellbooks:evasion", "irons_spellbooks:heartstop"
   );
   private static final List<String> SELF_HEAL = List.of(HEAL_SPELL);
   private static final List<String> HEAL = List.of("irons_spellbooks:blessing_of_life", "irons_spellbooks:healing_circle");

   public LunaEntity(EntityType<? extends TamableAnimal> type, Level level) {
      super(type, level);
      this.initializeLoadout(true, RANGED, MELEE, SELF_BUFF, SELF_HEAL, HEAL);
   }

   @Override
   public int[] getCustomMultiCastConfig(String spellId, int spellLevel) {
      return HEAL_SPELL.equals(spellId) ? new int[]{2, 3, 5} : super.getCustomMultiCastConfig(spellId, spellLevel);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag tag) {
      super.readAdditionalSaveData(tag);
      this.initializeLoadout(true, RANGED, MELEE, SELF_BUFF, SELF_HEAL, HEAL);
   }

   @Override
   protected int fixedSpellLevel(String id, int maxLevel) {
      return ELDRITCH_BLAST.equals(id) ? 1 : maxLevel;
   }
}
