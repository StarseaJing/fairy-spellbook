package fairyspellbook.test;

import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalRedirectTest {
    @Test
    void competingSolidTargetsDoNotStallTheFairy(@Plot.Size(40) Plot plot, @Bot.Name("RedirectOwner") Bot bot) {
        plot.fill(3, 5, 10, 37, 5, 26, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(20, 6, 24));
        bot.runOnServer(owner -> {
            var center = Vec3.atBottomCenterOf(plot.at(20, 6, 20));
            run(owner, center, 15);
            run(owner, center, -15);
        });
    }

    private static void run(ServerPlayer owner, Vec3 center, int offset) {
        var level = owner.serverLevel();
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
        var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
        var original = EntityType.IRON_GOLEM.create(level);
        var first = EntityType.SHULKER.create(level);
        var second = EntityType.SHULKER.create(level);
        assertNotNull(original);
        assertNotNull(first);
        assertNotNull(second);
        try {
            original.setNoAi(true);
            original.setPos(center.add(0, 0, -8));
            first.setNoAi(true);
            first.setPos(center.add(offset, 0, 0));
            second.setNoAi(true);
            second.setPos(center.add(-offset, 0, 0));
            fairy.tame(owner);
            fairy.setNoGravity(true);
            fairy.setPos(center.add(0, 0.25, 0));
            assertTrue(level.addFreshEntity(original));
            assertTrue(level.addFreshEntity(first));
            assertTrue(level.addFreshEntity(second));
            assertTrue(level.addFreshEntity(fairy));
            assertTrue(first.canBeCollidedWith() && second.canBeCollidedWith());
            assertTrue(fairy.hasLineOfSight(first) && fairy.hasLineOfSight(second));

            // The external redirect replaces an existing combat target, not an idle fairy's first target.
            fairy.setTarget(original);
            assertSame(original, fairy.getTarget());
            fairy.setTarget(first);
            assertSame(first, fairy.getTarget());
            var state = fairy.getClass().getMethod("getFairyState").invoke(fairy);
            state.getClass().getMethod("setBarrageAttackEnabled", boolean.class).invoke(state, false);
            int dash = state.getClass().getField("STANCE_DASH").getInt(null);
            state.getClass().getMethod("setStance", int.class, long.class)
                .invoke(state, dash, level.getGameTime() + 240);
            approach(level, fairy, first, second, original);

            first.discard();
            fairy.setTarget(second);
            assertSame(second, fairy.getTarget(), "Discarded target retained its lock");
            approach(level, fairy, second, null, null);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        } finally {
            fairy.discard();
            original.discard();
            first.discard();
            second.discard();
        }
    }

    private static void approach(ServerLevel level, TamableAnimal fairy, LivingEntity chosen, LivingEntity competitor, LivingEntity previousTarget) {
        int stalled = 0;
        for (int tick = 0; tick < 100; tick++) {
            // Simulate two simultaneous redirects in both orders, including brief changes within one tick.
            if (competitor != null && (tick & 1) == 0) {
                fairy.setTarget(competitor);
                assertSame(chosen, fairy.getTarget());
            }
            fairy.setTarget(chosen);
            if (previousTarget != null) fairy.setTarget(previousTarget);
            if (competitor != null && (tick & 1) != 0) fairy.setTarget(competitor);
            assertSame(chosen, fairy.getTarget());
            var previous = fairy.position();
            level.tickNonPassenger(fairy);
            assertSame(chosen, fairy.getTarget());
            assertTrue(level.noCollision(fairy, fairy.getBoundingBox().deflate(1e-6)));
            assertTrue(previous.distanceToSqr(fairy.position()) < 1, "Unexpected jump during pursuit");
            if (fairy.distanceTo(chosen) <= 3.5 && fairy.hasLineOfSight(chosen)) {
                // Continue the competing assignments across multiple lock renewal windows.
                if (competitor == null || tick >= 32) return;
                stalled = 0;
            } else {
                stalled = previous.distanceToSqr(fairy.position()) < 1e-6 ? stalled + 1 : 0;
                assertTrue(stalled < 8, "Fairy stopped outside melee range");
            }
        }
        fail("Fairy never reached the solid target, distance=" + fairy.distanceTo(chosen));
    }
}
