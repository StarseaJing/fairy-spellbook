package cn.blockforge.generated.fairyspellbook.entity;

import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 仅法术生成的实体参与铁魔法的召回和反魔法处理。 */
public final class SummonedFairyEntity extends TamableFairyEntity implements IMagicSummon {
   public SummonedFairyEntity(EntityType<? extends SummonedFairyEntity> type, Level level) {
      super(type, level);
   }

   @Override
   public void onUnSummon() {
      if (!this.level().isClientSide && !this.isRemoved()) this.discard();
   }
}
