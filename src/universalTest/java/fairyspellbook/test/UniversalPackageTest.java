package fairyspellbook.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalPackageTest {
    @Test
    void installedVariantRegistersAndCasts(Game game, @Bot.Name("UniversalCaster") Bot bot) {
        var modern = usesIron4();
        var summonType = BuiltInRegistries.ENTITY_TYPE.get(id("summoned_cirno"));
        assertNotNull(summonType);

        bot.runOnServer(player -> {
            assertTrue(player.getServer().isDedicatedServer());
            assertTrue(player.getServer().getRecipeManager().byKey(id("arcane_candy")).isPresent());
            castIceFairy(player, modern);
        });
        game.await().within(100).as("Ice Fairy summoned from the installed variant").until(() -> bot.onServer(player -> {
            var bounds = new AABB(player.blockPosition()).inflate(24);
            return !player.serverLevel().getEntities(summonType, bounds, entity -> entity.isAlive()).isEmpty();
        }));
        bot.runOnServer(player -> {
            var bounds = new AABB(player.blockPosition()).inflate(24);
            var cirno = assertInstanceOf(TamableAnimal.class,
                player.serverLevel().getEntities(summonType, bounds, Entity::isAlive).getFirst());
            assertEquals(player.getUUID(), cirno.getOwnerUUID());
            assertEquals(50.0f, cirno.getMaxHealth(), 0.01f);
            assertEquals("cn.blockforge.generated.fairyspellbook." + (modern ? "" : "iron3.") + "entity.SummonedCirnoEntity",
                cirno.getClass().getName());
            castIceFairy(player, modern);
        });
        game.await().within(100).as("Ice Fairy recalled").until(() -> bot.onServer(player ->
            player.serverLevel().getEntities(summonType, new AABB(player.blockPosition()).inflate(24), Entity::isAlive).isEmpty()));
    }

    @Test
    void followsOwnerThroughHighAndLowOpenings(Game game, @Plot.Size(24) Plot plot, @Bot.Name("FlightOwner") Bot bot) {
        flightChamber(plot);
        plot.fill(6, 5, 5, 6, 10, 11, Blocks.STONE).fill(6, 8, 10, 6, 9, 10, Blocks.AIR);
        plot.fill(11, 5, 5, 11, 10, 11, Blocks.STONE).fill(11, 5, 6, 11, 6, 6, Blocks.AIR);
        plot.fill(11, 5, 6, 11, 5, 6, Blocks.STONE_SLAB);
        bot.moveTo(plot.dimension(), plot.at(17, 5, 8));
        var flight = bot.onServer(owner -> new Flight(spawnFairy(owner, plot, 2), owner));
        flight.verify(game, bot, plot.at(6, 8, 10), plot.at(11, 5, 6));
    }

    @Test
    void pursuesEnemyThroughSideOpening(Game game, @Plot.Size(24) Plot plot, @Bot.Name("CombatOwner") Bot bot) {
        flightChamber(plot);
        plot.fill(7, 5, 5, 7, 10, 11, Blocks.STONE).fill(7, 5, 10, 7, 6, 10, Blocks.AIR);
        // Keep the owner on the starting side. Only the combat goal should cross this wall.
        bot.moveTo(plot.dimension(), plot.at(3, 5, 6));
        var flight = bot.onServer(owner -> {
            var level = owner.serverLevel();
            var enemy = EntityType.IRON_GOLEM.create(level);
            assertNotNull(enemy);
            enemy.setNoAi(true);
            enemy.setPos(Vec3.atBottomCenterOf(plot.at(17, 5, 8)));
            assertTrue(level.addFreshEntity(enemy));
            var fairy = spawnFairy(owner, plot, 2);
            fairy.setTarget(enemy);
            assertSame(enemy, fairy.getTarget());
            return new Flight(fairy, enemy);
        });
        flight.verify(game, bot, plot.at(7, 5, 10));
    }

    @Test
    void retreatsSidewaysWhenBackedAgainstWall(Game game, @Plot.Size(24) Plot plot, @Bot.Name("RetreatOwner") Bot bot) {
        flightChamber(plot);
        plot.fill(2, 5, 5, 2, 10, 11, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(5, 5, 6));
        var fairy = bot.onServer(owner -> {
            var enemy = EntityType.IRON_GOLEM.create(owner.serverLevel());
            assertNotNull(enemy);
            enemy.setNoAi(true);
            enemy.setPos(Vec3.atBottomCenterOf(plot.at(6, 5, 8)));
            assertTrue(owner.serverLevel().addFreshEntity(enemy));
            var pet = spawnFairy(owner, plot, 4);
            pet.setTarget(enemy);
            assertSame(enemy, pet.getTarget());
            try {
                var state = pet.getClass().getMethod("getFairyState").invoke(pet);
                int retreat = state.getClass().getField("STANCE_RETREAT").getInt(null);
                state.getClass().getMethod("setStance", int.class, long.class)
                    .invoke(state, retreat, owner.level().getGameTime() + 40);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
            return pet;
        });
        game.await().within(40).as("Fairy retreats sideways away from the golem").until(() -> bot.onServer(owner -> {
            var target = fairy.getTarget();
            assertNotNull(target);
            assertTrue(owner.serverLevel().noCollision(fairy, fairy.getBoundingBox().deflate(1e-6)));
            Vec3 delta = fairy.position().subtract(target.position());
            return delta.horizontalDistance() > 3.6 && Math.abs(delta.z) > 1.0 && fairy.hasLineOfSight(target);
        }));
    }

    private static void flightChamber(Plot plot) {
        // A closed box rules out flying over, under or around the entire test fixture.
        plot.fill(1, 4, 4, 20, 11, 12, Blocks.STONE).fill(2, 5, 5, 19, 10, 11, Blocks.AIR);
    }

    private static TamableAnimal spawnFairy(ServerPlayer owner, Plot plot, int x) {
        var level = owner.serverLevel();
        var type = BuiltInRegistries.ENTITY_TYPE.get(id("tamable_fairy"));
        var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
        fairy.tame(owner);
        fairy.setNoGravity(true);
        fairy.setPos(Vec3.atBottomCenterOf(plot.at(x, 5, 8)).add(0, 0.25, 0));
        assertTrue(level.addFreshEntity(fairy));
        return fairy;
    }

    private static final class Flight {
        private final TamableAnimal fairy;
        private final LivingEntity destination;
        private Vec3 previous;

        Flight(TamableAnimal fairy, LivingEntity destination) {
            this.fairy = fairy;
            this.destination = destination;
            this.previous = fairy.position();
            assertFalse(fairy.hasLineOfSight(destination));
        }

        void verify(Game game, Bot bot, BlockPos... openings) {
            List<BlockPos> remaining = new ArrayList<>(List.of(openings));
            game.await().within(240).as("Fairy passes wall openings in order and reaches its destination")
                .until(() -> bot.onServer(owner -> {
                    assertTrue(fairy.isAlive());
                    assertTrue(owner.serverLevel().noCollision(fairy, fairy.getBoundingBox().deflate(1e-6)),
                        () -> "Fairy inside a wall at " + fairy.position());
                    assertTrue(fairy.position().distanceToSqr(previous) < 1.0,
                        () -> "Fairy jumped from " + previous + " to " + fairy.position());
                    previous = fairy.position();
                    if (!remaining.isEmpty() && fairy.blockPosition().equals(remaining.getFirst())) remaining.removeFirst();
                    boolean combat = destination != owner;
                    if (combat) assertSame(destination, fairy.getTarget());
                    assertTrue(fairy.tickCount < 230, () -> "Stalled at " + fairy.position()
                        + " heading for " + destination.position() + ", remaining openings " + remaining);
                    if (fairy.distanceTo(destination) > (combat ? 8 : 4) || !fairy.hasLineOfSight(destination)) return false;
                    assertTrue(remaining.isEmpty(), () -> "Fairy bypassed " + remaining);
                    return true;
                }));
        }
    }

    static boolean usesIron4() {
        return ModList.get().getModContainerById("irons_spellbooks").orElseThrow().getModInfo().getVersion()
            .compareTo(new DefaultArtifactVersion("1.21.1-4.0.0")) >= 0;
    }

    private static void castIceFairy(ServerPlayer player, boolean modern) {
        var source = player.createCommandSourceStack().withPermission(4);
        String command = (modern ? "cast entity @s " : "cast @s ") + "fairy_spellbook:ice_fairy 2";
        try {
            assertTrue(player.getServer().getCommands().getDispatcher().execute(command, source) > 0, command);
        } catch (CommandSyntaxException error) {
            throw new AssertionError(command, error);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("fairy_spellbook", path);
    }
}
