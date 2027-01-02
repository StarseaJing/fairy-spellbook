package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

final class FairySelfBuffRegression {
   static void verify(ServerLevel level) {
      Player owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "BuffOwner"));
      Vec3 center = Vec3.atBottomCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 48));
      try {
         owner.setPos(center.add(-10, 0, 0));
         check(level.addFreshEntity(owner), "Cannot add buff owner");
         checkPriority(level, center, owner, FairyState.MODE_RANGED);
         checkPriority(level, center, owner, FairyState.MODE_MELEE);
         // Life Link requires an owner. A failed pre-cast must not block the attack.
         checkPriority(level, center, null, FairyState.MODE_MELEE);
         System.out.println("FAIRY_SELF_BUFF_PASS: self before ranged and melee, cooldown and failed cast fallback");
      } finally {
         owner.discard();
      }
   }

   private static void checkPriority(ServerLevel level, Vec3 center, Player owner, int attackMode) {
      var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
      TamableAnimal pet = fairy;
      LivingEntity enemy = EntityType.IRON_GOLEM.create(level);
      try {
         if (owner != null) {
            pet.setTame(true);
            pet.setOwnerUUID(owner.getUUID());
         }
         pet.setPos(center);
         pet.setNoGravity(true);
         enemy.setPos(center.add(2, 0, 0));
         check(level.addFreshEntity(pet) && level.addFreshEntity(enemy), "Cannot add buff test entities");
         var state = fairy.getFairyState();
         state.setBarrageAttackEnabled(false);
         state.setSpell(0, scroll(SpellRegistry.HEAT_SURGE_SPELL.get()));
         state.setSlotMode(0, attackMode);
         state.setSpell(3, scroll(FairySpellbook.LIFE_LINK_SPELL.get()));
         state.setSlotMode(3, FairyState.MODE_SELF_BUFF);
         tick(level, pet, 4);
         check(state.getLastCastSlot() == -1, "Combat buff cast outside combat");

         long now = level.getGameTime();
         check(fairy.respondToAttack(enemy), "Invalid combat target");
         state.setNextCastAt(now);
         if (attackMode == FairyState.MODE_MELEE) state.setStance(FairyState.STANCE_DASH, now + 80);
         tick(level, pet, 4);
         if (owner != null) {
            check(state.getLastCastSlot() == 3 && state.isContinuousCasting(), "Attack preempted Life Link");
            check(pet.getUUID().equals(state.getContinuousCast().getTargetUuid()), "Buff did not target the caster");
            check(state.isSpellReady(0, now), "Unused attack entered cooldown");
            tick(level, pet, 48);
            check(pet.hasEffect(FairySpellbook.LIFE_LINK_EFFECT.get()), "Life Link never reached caster");
            // Only the pet ticks in this callback. Advance its global cast gate, not the spell cooldown.
            state.setNextCastAt(now);
            tick(level, pet, 4);
         }
         check(!state.isSpellReady(3, now), "Buff did not enter cooldown");
         check(state.getLastCastSlot() == 0, "Buff cooldown or failed pre-cast blocked attack");
      } finally {
         pet.discard();
         enemy.discard();
      }
   }

   private static ItemStack scroll(AbstractSpell spell) {
      ItemStack result = new ItemStack(ItemRegistry.SCROLL.get());
      ISpellContainer.createScrollContainer(spell, 1, result);
      return result;
   }

   private static void tick(ServerLevel level, TamableAnimal pet, int count) {
      for (int tick = 0; tick < count; tick++) {
         pet.setNoAi(true);
         pet.setDeltaMovement(Vec3.ZERO);
         level.tickNonPassenger(pet);
      }
   }

   private static void check(boolean success, String message) {
      if (!success) throw new AssertionError(message);
   }
}
