package fairyspellbook.test;

import java.util.ArrayList;
import java.util.List;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalRoofTest {
    private static final int RADIUS = 30;

    @Test
    void fliesAroundOpenEdgeForCombatAndFollow(@Plot.Size(x = 80, y = 24, z = 80) Plot plot,
                                               @Bot.Name("RoofOwner") Bot bot) {
        BlockPos center = plot.at(40, 12, 40);
        plot.fill(39, 7, 39, 43, 7, 41, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(42, 8, 40));
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            List<BlockPos> placed = new ArrayList<>();
            try {
                for (int x = -RADIUS; x <= RADIUS; x++) {
                    for (int z = -RADIUS; z <= RADIUS; z++) {
                        if (x * x + z * z > RADIUS * RADIUS) continue;
                        BlockPos pos = center.offset(x, 0, z);
                        assertTrue(level.getBlockState(pos).is(Blocks.AIR));
                        assertTrue(level.setBlock(pos, Blocks.STONE.defaultBlockState(), 2));
                        placed.add(pos);
                    }
                }
                // The owner stays below the disk. Chase a hostile target above it, then
                // start a fresh idle pet up there and require a return flight to the owner.
                fly(owner, Vec3.atBottomCenterOf(center), true, false);
                fly(owner, Vec3.atBottomCenterOf(center), true, true);
                fly(owner, Vec3.atBottomCenterOf(center), false, false);
            } finally {
                for (BlockPos pos : placed) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        });
    }

    private static void fly(ServerPlayer owner, Vec3 center, boolean combat, boolean moving) {
        var level = owner.serverLevel();
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
        var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
        var enemy = combat ? EntityType.IRON_GOLEM.create(level) : null;
        String mode = moving ? "combat moving" : combat ? "combat up" : "follow down";
        try {
            fairy.tame(owner);
            fairy.setNoGravity(true);
            fairy.setPos(center.add(0, combat ? -4 : 1, 0));
            assertTrue(level.addFreshEntity(fairy));
            if (combat) {
                assertNotNull(enemy);
                enemy.setNoAi(true);
                enemy.setPos(center.add(0, 1, 0));
                assertTrue(level.addFreshEntity(enemy));
                fairy.setTarget(enemy);
                assertSame(enemy, fairy.getTarget());
            }
            LivingEntity goal = combat ? enemy : owner;
            assertFalse(fairy.hasLineOfSight(goal));
            double farthest = 0;
            // Run only the pet's real server tick, so every displacement is observed.
            for (int tick = 1; tick <= 640; tick++) {
                if (moving) enemy.setPos(center.add(8 * Math.sin(tick * 0.0525), 1, 8 * Math.cos(tick * 0.0525)));
                Vec3 previous = fairy.position();
                level.tickNonPassenger(fairy);
                Vec3 relative = fairy.position().subtract(center);
                farthest = Math.max(farthest, relative.horizontalDistance());
                assertTrue(fairy.position().distanceToSqr(previous) < 1, () -> mode + " jumped at " + relative);
                assertTrue(level.noCollision(fairy, fairy.getBoundingBox().deflate(1e-6)), () -> mode + " clipped at " + relative);
                if (combat) assertSame(enemy, fairy.getTarget());
                if (fairy.distanceTo(goal) <= (combat ? 8 : 4) && fairy.hasLineOfSight(goal)) {
                    assertTrue(farthest >= RADIUS - 0.5, mode + " missed the roof edge");
                    return;
                }
            }
            fail(mode + " stalled at " + fairy.position().subtract(center) + ", farthest radius " + farthest);
        } finally {
            if (enemy != null) enemy.discard();
            fairy.discard();
        }
    }
}
