package cn.blockforge.generated.fairyspellbook.entity;

import io.redspace.skillcasting.summon.ISummon;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/** 仅法术生成的实体参与铁魔法的召回和反魔法处理。 */
public final class SummonedCirnoEntity extends CirnoEntity implements ISummon {
   public SummonedCirnoEntity(EntityType<? extends SummonedCirnoEntity> type, Level level) {
      super(type, level);
   }

   @Override
   public void onUnsummon() {
      if (!this.level().isClientSide && !this.isRemoved()) this.discard();
   }
}
