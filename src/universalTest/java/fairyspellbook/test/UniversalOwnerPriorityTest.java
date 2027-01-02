package fairyspellbook.test;

import java.util.List;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalOwnerPriorityTest {
    @Test
    void ownerHitsSupersedeAnObstructedTargetOnlyOnce(Game game, @Plot.Size(32) Plot plot,
                                                        @Bot.Name("AssistOwner") Bot bot) {
        plot.fill(1, 4, 1, 30, 4, 30, Blocks.STONE);
        plot.fill(16, 5, 11, 16, 8, 13, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(12, 5, 12));
        bot.runOnServer(owner -> owner.setGameMode(GameType.SURVIVAL));
        game.ticks(65); // Real player damage must outlast spawn immunity.
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var origin = owner.position();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var pet = assertInstanceOf(TamableAnimal.class, type.create(level));
            var blocked = EntityType.ZOMBIE.create(level);
            var attacked = EntityType.ZOMBIE.create(level);
            var attacker = EntityType.SKELETON.create(level);
            assertNotNull(blocked);
            assertNotNull(attacked);
            assertNotNull(attacker);
            var entities = List.of(pet, blocked, attacked, attacker);
            int previousTick = owner.tickCount;
            try {
                pet.tame(owner);
                pet.setNoGravity(true);
                pet.setPos(origin.add(1, 0, 0));
                blocked.setPos(origin.add(7, 0, 0));
                attacked.setPos(origin.add(0, 0, 2));
                attacker.setPos(origin.add(-2, 0, 1));
                for (Entity entity : entities) assertTrue(level.addFreshEntity(entity));
                assertFalse(pet.hasLineOfSight(blocked));
                assertTrue(pet.hasLineOfSight(attacker));
                assertTrue(pet.hasLineOfSight(attacked));

                owner.setLastHurtByMob(attacker);
                owner.tickCount += 210;
                observe(level, owner, pet, 4);
                assertNull(pet.getTarget(), "Expired owner history acquired a target");
                pet.setTarget(blocked);
                observe(level, owner, pet, 4);
                assertSame(blocked, pet.getTarget());

                owner.attack(attacked);
                assertSame(attacked, owner.getLastHurtMob(), "Owner missed the new enemy");
                observe(level, owner, pet, 4);
                assertSame(attacked, pet.getTarget(), "New attack failed to interrupt a blocked target");
                pet.setTarget(blocked);
                observe(level, owner, pet, 8);
                assertSame(blocked, pet.getTarget(), "Repeated stale outgoing record");

                assertTrue(owner.hurt(level.damageSources().mobAttack(attacker), 2));
                assertSame(attacker, owner.getLastHurtByMob());
                observe(level, owner, pet, 4);
                assertSame(attacker, pet.getTarget(), "New incoming hit lost to blocked target or older outgoing hit");
                observe(level, owner, pet, 8);
                assertSame(attacker, pet.getTarget(), "Old outgoing hit reclaimed target");
                for (int tick = 0; tick < 8; tick++) {
                    pet.setTarget(blocked);
                    observe(level, owner, pet, 1);
                    assertSame(blocked, pet.getTarget(), "Repeated external taunt fought a stale owner record");
                }
                assertSame(attacked, owner.getLastHurtMob(), "Fairy rewrote the owner's combat history");
                assertSame(attacker, owner.getLastHurtByMob());
                attacker.setTarget(owner);
                observe(level, owner, pet, 4);
                assertSame(attacker, pet.getTarget(), "Visible close threat lost to an obstructed target");
            } finally {
                owner.tickCount = previousTick;
                owner.setLastHurtByMob(null);
                owner.setLastHurtMob(null);
                entities.forEach(Entity::discard);
            }
        });
    }

    private static void observe(ServerLevel level, Player owner, TamableAnimal pet, int ticks) {
        for (int i = 0; i < ticks; i++) {
            pet.setNoAi(true);
            pet.setDeltaMovement(Vec3.ZERO);
            owner.tickCount++;
            level.tickNonPassenger(pet);
        }
    }
}
