package cn.blockforge.generated.fairyspellbook.entity;

import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** 仅法术生成的实体参与铁魔法的召回和反魔法处理。 */
public final class SummonedFairyEntity extends TamableFairyEntity implements IMagicSummon {
   private static final String FEAST_LEVEL_TAG = "FeastLevel";
   private int feastLevel = 1;

   public SummonedFairyEntity(EntityType<? extends SummonedFairyEntity> type, Level level) {
      super(type, level);
   }

   public void initializeFeastHealth(int spellLevel) {
      this.feastLevel = Mth.clamp(spellLevel, 1, 4);
      this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.getFairyBaseMaxHealth());
      this.setHealth(this.getMaxHealth());
   }

   public static int maxHealthForFeastLevel(int spellLevel) {
      return 10 + Mth.clamp(spellLevel, 1, 4) * 10;
   }

   @Override
   protected double getFairyBaseMaxHealth() {
      return maxHealthForFeastLevel(this.feastLevel);
   }

   @Override
   public void addAdditionalSaveData(CompoundTag compound) {
      super.addAdditionalSaveData(compound);
      compound.putInt(FEAST_LEVEL_TAG, this.feastLevel);
   }

   @Override
   public void readAdditionalSaveData(CompoundTag compound) {
      this.feastLevel = Mth.clamp(compound.getInt(FEAST_LEVEL_TAG), 1, 4);
      super.readAdditionalSaveData(compound);
   }

   @Override
   public void onUnSummon() {
      if (!this.level().isClientSide && !this.isRemoved()) this.discard();
   }
}
