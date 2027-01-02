package fairyspellbook.test;

import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalGuardTest {
    @Test
    void passiveFairyFiresBeforeOwnerIsHurt(@Plot.Size(24) Plot plot, @Bot.Name("GuardOwner") Bot bot) {
        plot.fill(1, 5, 1, 22, 5, 22, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(12, 6, 12));
        bot.runOnServer(owner -> {
            owner.setGameMode(GameType.SURVIVAL);
            var level = owner.serverLevel();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
            var idle = EntityType.ZOMBIE.create(level);
            var threat = EntityType.SKELETON.create(level);
            assertNotNull(idle);
            assertNotNull(threat);
            try {
                fairy.tame(owner);
                fairy.setNoGravity(true);
                fairy.setPos(Vec3.atBottomCenterOf(plot.at(13, 6, 13)).add(0, 0.5, 0));
                idle.setPos(Vec3.atBottomCenterOf(plot.at(10, 6, 12)));
                threat.setPos(Vec3.atBottomCenterOf(plot.at(18, 6, 12)));
                assertTrue(level.addFreshEntity(fairy));
                assertTrue(level.addFreshEntity(idle));
                assertTrue(level.addFreshEntity(threat));

                // Only tick the fairy. No enemy can land a hit to trigger ordinary retaliation.
                idle.setTarget(threat);
                for (int i = 0; i < 12; i++) level.tickNonPassenger(fairy);
                assertNull(fairy.getTarget(), "Passive mode selected a bystander");
                threat.setTarget(owner);
                assertSame(owner, threat.getTarget());
                for (int i = 0; i < 4; i++) level.tickNonPassenger(fairy);
                assertSame(threat, fairy.getTarget());
                for (int i = 0; i < 8; i++) level.tickNonPassenger(fairy);
                var shots = level.getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(20), shot -> shot.getOwner() == fairy);
                assertFalse(shots.isEmpty(), "Fairy locked the threat but did not fire");
                assertNull(owner.getLastHurtByMob());
                assertNull(owner.getLastHurtMob());
            } finally {
                level.getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(20), shot -> shot.getOwner() == fairy)
                    .forEach(Projectile::discard);
                threat.discard();
                idle.discard();
                fairy.discard();
            }
        });
    }

    @Test
    void guardChecksOnlyTheThreatenedVictimsRadius(Game game, @Plot.Size(52) Plot plot, @Bot.Name("RangeOwner") Bot bot) {
        plot.fill(1, 5, 1, 50, 5, 50, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(15, 6, 20));
        bot.runOnServer(owner -> owner.setGameMode(GameType.SURVIVAL));
        // Allow the server player's initial damage immunity to expire before testing real hits.
        game.ticks(65);
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var center = owner.position();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var pet = assertInstanceOf(TamableAnimal.class, type.create(level));
            var enemy = EntityType.ZOMBIE.create(level);
            var other = EntityType.SKELETON.create(level);
            var archer = EntityType.SKELETON.create(level);
            var attacker = EntityType.ZOMBIE.create(level);
            assertNotNull(enemy);
            assertNotNull(other);
            assertNotNull(archer);
            assertNotNull(attacker);
            try {
                pet.tame(owner);
                pet.setNoGravity(true);
                pet.setPos(center.add(6, 0, 0));
                assertTrue(level.addFreshEntity(pet));
                enemy.setPos(center.add(10.01, 0, 0));
                assertTrue(level.addFreshEntity(enemy));
                enemy.setTarget(owner);
                assertSame(owner, enemy.getTarget());
                observe(level, pet);
                assertNull(pet.getTarget(), "Mob near pet but outside owner's range");
                enemy.setTarget(pet);
                assertSame(pet, enemy.getTarget());
                enemy.setPos(center.add(-4.01, 0, 0));
                observe(level, pet);
                assertNull(pet.getTarget(), "Mob near owner but outside pet's range");
                enemy.setPos(pet.position().add(6, 8.01, 0));
                observe(level, pet);
                assertNull(pet.getTarget(), "Out of spherical range");
                enemy.setPos(pet.position().add(6, 8, 0));
                observe(level, pet);
                assertSame(enemy, pet.getTarget(), "No self-defense at exactly 10");
                enemy.setPos(pet.position().add(5, 0, 0));
                for (int i = 0; i < 8; i++) level.tickNonPassenger(pet);
                assertFalse(level.getEntitiesOfClass(Projectile.class, pet.getBoundingBox().inflate(16),
                    shot -> shot.getOwner() == pet).isEmpty(), "No preemptive self-defense shot");
                assertNull(pet.getLastHurtByMob());
                enemy.discard();

                other.setPos(center.add(-10, 0, 0));
                assertTrue(level.addFreshEntity(other));
                other.setTarget(owner);
                observe(level, pet);
                assertSame(other, pet.getTarget(), "No owner defense at exactly 10");
                other.setPos(center.add(14, 0, 0));
                for (int i = 0; i < 12; i++) observe(level, pet);
                assertSame(other, pet.getTarget(), "Lost ongoing threat during pursuit");
                other.setTarget(null);
                for (int i = 0; i < 6; i++) observe(level, pet);
                assertSame(other, pet.getTarget(), "Released on transient target loss");
                other.setTarget(pet);
                observe(level, pet);
                other.setTarget(null);
                for (int i = 0; i < 6; i++) observe(level, pet);
                assertSame(other, pet.getTarget());
                for (int i = 0; i < 5; i++) observe(level, pet);
                assertNull(pet.getTarget(), "Stuck on a mob that abandoned the attack");
                other.discard();

                archer.setPos(center.add(28, 0, 0));
                assertTrue(level.addFreshEntity(archer));
                archer.setTarget(pet);
                observe(level, pet);
                assertNull(pet.getTarget());
                assertTrue(pet.hurt(level.damageSources().mobAttack(archer), 1));
                assertSame(archer, pet.getTarget(), "Long-range self retaliation missing");
                archer.discard();

                attacker.setPos(center.add(28, 0, 0));
                assertTrue(level.addFreshEntity(attacker));
                attacker.setTarget(owner);
                observe(level, pet);
                assertNull(pet.getTarget());
                assertTrue(owner.hurt(level.damageSources().mobAttack(attacker), 1), "Owner did not receive test damage at tick " + owner.tickCount);
                observe(level, pet);
                assertSame(attacker, pet.getTarget(), "Long-range owner retaliation missing");
            } finally {
                level.getEntitiesOfClass(Projectile.class, pet.getBoundingBox().inflate(20), shot -> shot.getOwner() == pet)
                    .forEach(Projectile::discard);
                attacker.discard();
                archer.discard();
                other.discard();
                enemy.discard();
                pet.discard();
            }
        });
    }

    // Suppress vanilla motion each tick to keep 10.00 and 10.01 measurements exact.
    private static void observe(ServerLevel level, TamableAnimal pet) {
        for (int i = 0; i < 4; i++) {
            pet.setNoAi(true);
            pet.setDeltaMovement(Vec3.ZERO);
            level.tickNonPassenger(pet);
        }
    }
}
