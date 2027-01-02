package fairyspellbook.test;

import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalDoorTest {
    @Test
    void followsAndWandersThroughWoodenDoorsOnly(@Plot.Size(24) Plot plot, @Bot.Name("DoorOwner") Bot bot) {
        // A sealed, one-block-wide corridor with no alternate route.
        plot.fill(2, 5, 7, 22, 8, 9, Blocks.STONE).fill(3, 6, 8, 21, 7, 8, Blocks.AIR);
        bot.moveTo(plot.dimension(), plot.at(19, 6, 8));
        bot.runOnServer(owner -> {
            BlockPos door = plot.at(12, 6, 8);
            corridor(owner, door, Blocks.OAK_DOOR, false, false);
            corridor(owner, door, Blocks.OAK_DOOR, true, false);
            corridor(owner, door, Blocks.IRON_DOOR, false, false);
            // The return point for a wandering fairy is one block above its center.
            // Lower the far landing so this point lies inside the low corridor.
            for (int x = 3; x <= 9; x++) {
                owner.serverLevel().setBlock(door.offset(x, -2, 0), Blocks.STONE.defaultBlockState(), 2);
                owner.serverLevel().setBlock(door.offset(x, -1, 0), Blocks.AIR.defaultBlockState(), 2);
            }
            corridor(owner, door, Blocks.OAK_DOOR, false, true);
        });
    }

    private static void corridor(ServerPlayer owner, BlockPos door, Block block, boolean open, boolean wander) {
        var level = owner.serverLevel();
        var lower = block.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST)
            .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER).setValue(DoorBlock.OPEN, open);
        level.setBlock(door, lower, 18);
        level.setBlock(door.above(), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 18);
        var pet = spawn(owner, Vec3.atBottomCenterOf(door).add(-6, 0.25, 0));
        try {
            if (wander) {
                pet.getClass().getMethod("setBehaviour", int.class).invoke(pet, 2);
                var state = pet.getClass().getMethod("getFairyState").invoke(pet);
                state.getClass().getMethod("setWanderRadius", int.class).invoke(state, 4);
                var center = Vec3.atBottomCenterOf(door).add(7, -1, 0);
                state.getClass().getMethod("setWanderCenter", double.class, double.class, double.class)
                    .invoke(state, center.x, center.y, center.z);
            }
            observe(level, pet, door, block, open, block == Blocks.IRON_DOOR,
                wander ? "wander" : "follow", Direction.EAST);
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        } finally {
            pet.discard();
        }
    }

    @Test
    void dashesThroughWoodenTrapdoorsInBothDirections(@Plot.Size(24) Plot plot, @Bot.Name("HatchOwner") Bot bot) {
        plot.fill(11, 3, 11, 13, 21, 13, Blocks.STONE).fill(12, 4, 12, 12, 20, 12, Blocks.AIR);
        plot.fill(15, 6, 11, 19, 6, 13, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(17, 7, 12));
        bot.runOnServer(owner -> {
            BlockPos hatch = plot.at(12, 12, 12);
            shaft(owner, hatch, Blocks.OAK_TRAPDOOR, Direction.UP);
            shaft(owner, hatch, Blocks.OAK_TRAPDOOR, Direction.DOWN);
            shaft(owner, hatch, Blocks.WAXED_EXPOSED_COPPER_TRAPDOOR, Direction.UP);
            shaft(owner, hatch, Blocks.COPPER_TRAPDOOR, Direction.DOWN);
            shaft(owner, hatch, Blocks.IRON_TRAPDOOR, Direction.UP);
        });
    }

    private static void shaft(ServerPlayer owner, BlockPos hatch, Block block, Direction direction) {
        var level = owner.serverLevel();
        int sign = direction.getStepY();
        level.setBlock(hatch, block.defaultBlockState().setValue(TrapDoorBlock.FACING, Direction.NORTH)
            .setValue(TrapDoorBlock.HALF, sign > 0 ? Half.BOTTOM : Half.TOP)
            .setValue(TrapDoorBlock.OPEN, false), 2);
        var center = Vec3.atBottomCenterOf(hatch);
        var pet = spawn(owner, center.add(0, -6 * sign, 0));
        var enemy = EntityType.ZOMBIE.create(level);
        assertNotNull(enemy);
        try {
            enemy.setNoAi(true);
            enemy.setPos(center.add(0, 6 * sign, 0));
            assertTrue(level.addFreshEntity(enemy));
            assertFalse(pet.hasLineOfSight(enemy));
            pet.setTarget(enemy);
            assertSame(enemy, pet.getTarget());
            var state = pet.getClass().getMethod("getFairyState").invoke(pet);
            state.getClass().getMethod("setBarrageAttackEnabled", boolean.class).invoke(state, false);
            int dash = state.getClass().getField("STANCE_DASH").getInt(null);
            state.getClass().getMethod("setStance", int.class, long.class)
                .invoke(state, dash, level.getGameTime() + 240);
            observe(level, pet, hatch, block, false, block == Blocks.IRON_TRAPDOOR, "dash", direction);
            assertSame(enemy, pet.getTarget());
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        } finally {
            enemy.discard();
            pet.discard();
        }
    }

    private static TamableAnimal spawn(ServerPlayer owner, Vec3 start) {
        var level = owner.serverLevel();
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
        var pet = assertInstanceOf(TamableAnimal.class, type.create(level));
        pet.tame(owner);
        pet.setNoGravity(true);
        pet.setPos(start);
        assertTrue(level.addFreshEntity(pet));
        return pet;
    }

    private static void observe(ServerLevel level, TamableAnimal pet, BlockPos passage, Block block, boolean initiallyOpen,
                                boolean iron, String mode, Direction direction) {
        String context = mode + " " + direction + " " + block + " initiallyOpen=" + initiallyOpen;
        boolean opened = initiallyOpen;
        int passed = -1;
        Vec3 center = Vec3.atCenterOf(passage);
        Vec3 axis = Vec3.atLowerCornerOf(direction.getNormal());
        for (int tick = 0; tick < (iron ? 60 : 200); tick++) {
            if (iron && tick == 30) {
                // Also test point-blank interaction if pathfinding already rejected the route from afar.
                Vec3 bottom = Vec3.atBottomCenterOf(passage);
                pet.setPos(direction == Direction.EAST ? bottom.add(-1.25, 0.25, 0) : bottom.add(0, -1.8, 0));
            }
            Vec3 before = pet.position();
            level.tickNonPassenger(pet);
            var state = level.getBlockState(passage);
            assertTrue(state.is(block), context);
            boolean open = state.getValue(BlockStateProperties.OPEN);
            if (direction == Direction.EAST) {
                var upper = level.getBlockState(passage.above());
                assertTrue(upper.is(block), context);
                assertEquals(open, upper.getValue(DoorBlock.OPEN), context);
            }
            Vec3 relative = pet.getBoundingBox().getCenter().subtract(center);
            double progress = relative.dot(axis);
            assertTrue(before.distanceToSqr(pet.position()) < 1.0, () -> context + " jumped at " + relative);
            assertTrue(level.noCollision(pet, pet.getBoundingBox().deflate(1e-6)), () -> context + " clipped at " + relative);
            if (iron) {
                assertFalse(open, context);
                assertTrue(progress < 0, context);
                continue;
            }
            if (initiallyOpen) assertTrue(open, context + " closed a pre-opened door");
            if (!opened && open) {
                assertTrue(relative.length() < 4, () -> context + " opened remotely at " + relative);
                opened = true;
            }
            if (passed < 0 && progress > 1.4) {
                assertTrue(opened, context + " never opened");
                passed = tick;
            }
            if (passed >= 0) {
                if (initiallyOpen && tick - passed >= 30) return;
                if (!initiallyOpen && !open) return;
                assertTrue(tick - passed <= 30, context + " failed to close after passage");
            }
        }
        if (!iron) fail(context + " stalled at " + pet.position().subtract(center) + " opened=" + opened);
    }
}
