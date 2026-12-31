package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.effect.FairyIceTomb;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import io.redspace.ironsspellbooks.registries.SpellRegistry;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.cast.EntityCasterRef;
import io.redspace.skillcasting.cast.SkillcastingManager;
import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import java.util.Comparator;
import java.util.EnumSet;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.frog.Frog;

public final class CirnoFreezeFrogGoal extends Goal {
   private static final double SEARCH_RANGE = 10.0;
   private static final double CAST_RANGE = 2.5;
   private static final int COOLDOWN_TICKS = 600;
   private static final int PURSUIT_TICKS = 100;
   private final CirnoEntity cirno;
   private Frog frog;
   private long nextSearch;
   private long pursuitEnds;

   public CirnoFreezeFrogGoal(CirnoEntity cirno) {
      this.cirno = cirno;
      this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
   }

   @Override
   public boolean canUse() {
      long now = this.cirno.level().getGameTime();
      if (now < this.nextSearch || !this.canFreezeFrog(now)) {
         return false;
      }
      this.nextSearch = now + 10L;
      this.frog = this.cirno.level().getEntitiesOfClass(Frog.class, this.cirno.getBoundingBox().inflate(SEARCH_RANGE), this::isNearbyFrog)
         .stream().min(Comparator.comparingDouble(this.cirno::distanceToSqr)).orElse(null);
      return this.frog != null;
   }

   @Override
   public boolean canContinueToUse() {
      long now = this.cirno.level().getGameTime();
      return now < this.pursuitEnds && this.canFreezeFrog(now) && this.frog != null && this.isNearbyFrog(this.frog);
   }

   private boolean canFreezeFrog(long now) {
      FairyState state = this.cirno.getFairyState();
      return this.cirno.isFrogFreezeReady(now) && !this.cirno.isFairySitting() && !this.cirno.isCombatLocked()
         && this.cirno.getTarget() == null && !state.isContinuousCasting() && !state.isMultiCasting()
         && !FairySuppressionZone.suppresses(this.cirno);
   }

   private boolean isNearbyFrog(Frog candidate) {
      return candidate.isAlive() && !(candidate.getVehicle() instanceof IceTombEntity)
         && this.cirno.distanceToSqr(candidate) <= SEARCH_RANGE * SEARCH_RANGE;
   }

   @Override
   public void start() {
      this.pursuitEnds = this.cirno.level().getGameTime() + PURSUIT_TICKS;
      this.cirno.getNavigation().stop();
      this.cirno.setNoGravity(true);
   }

   @Override
   public void stop() {
      this.cirno.getNavigation().stop();
      this.frog = null;
      this.nextSearch = this.cirno.level().getGameTime() + 20L;
   }

   @Override
   public boolean requiresUpdateEveryTick() {
      return true;
   }

   @Override
   public void tick() {
      if (!this.canContinueToUse() || !(this.cirno.level() instanceof ServerLevel level)) {
         return;
      }
      this.cirno.getLookControl().setLookAt(this.frog, 30.0F, 45.0F);
      if (this.cirno.hasLineOfSight(this.frog)) {
         this.cirno.getNavigation().stop();
         if (this.cirno.distanceToSqr(this.frog) <= CAST_RANGE * CAST_RANGE) {
            if (FairyIceTomb.freeze(level, this.frog, false)) {
               this.cirno.showCastClip("iss:instant_projectile");
               AbstractSpell icicle = SpellRegistry.ICICLE_SPELL.get();
               CastContext context = SkillcastingManager.buildCastContext(new EntityCasterRef(this.cirno), icicle.holder(), 1, CastSource.EMPTY);
               icicle.provideOnCastSound(context)
                  .ifPresent(sound -> sound.play(level, this.cirno.position(), this.cirno.getSoundSource()));
               this.cirno.setNextFrogFreeze(level.getGameTime() + COOLDOWN_TICKS);
            }
            this.pursuitEnds = level.getGameTime();
         } else {
            this.cirno.getMoveControl().setWantedPosition(this.frog.getX(), this.frog.getY() + 0.6, this.frog.getZ(), 1.0);
         }
      } else if (this.cirno.tickCount % 8 == 0) {
         this.cirno.getNavigation().moveTo(this.frog, 1.0);
      }
   }
}
