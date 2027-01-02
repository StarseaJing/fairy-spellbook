package fairyspellbook.test;

import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalSelfBuffTest {
    @Test
    void selfBuffPrecedesBothAttackModesAndAllowsFallback(@Plot.Size(32) Plot plot, @Bot.Name("BuffOwner") Bot bot) {
        plot.fill(1, 4, 1, 30, 4, 30, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(4, 5, 12));
        bot.runOnServer(owner -> {
            var center = Vec3.atBottomCenterOf(plot.at(14, 5, 12));
            checkPriority(owner, center, true, "MODE_RANGED");
            checkPriority(owner, center, true, "MODE_MELEE");
            // Life Link requires an owner. A failed pre-cast must not block the attack.
            checkPriority(owner, center, false, "MODE_MELEE");
        });
    }

    private static void checkPriority(ServerPlayer owner, Vec3 center, boolean tame, String attackMode) {
        var level = owner.serverLevel();
        var fairyType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
        var pet = assertInstanceOf(TamableAnimal.class, fairyType.create(level));
        var enemy = EntityType.IRON_GOLEM.create(level);
        assertNotNull(enemy);
        try {
            if (tame) pet.tame(owner);
            pet.setPos(center);
            pet.setNoGravity(true);
            enemy.setPos(center.add(2, 0, 0));
            assertTrue(level.addFreshEntity(pet));
            assertTrue(level.addFreshEntity(enemy));
            var state = pet.getClass().getMethod("getFairyState").invoke(pet);
            var type = state.getClass();
            var setSpell = type.getMethod("setSpell", int.class, ItemStack.class);
            var mode = type.getMethod("setSlotMode", int.class, int.class);
            var next = type.getMethod("setNextCastAt", long.class);
            var last = type.getMethod("getLastCastSlot");
            var ready = type.getMethod("isSpellReady", int.class, long.class);
            type.getMethod("setBarrageAttackEnabled", boolean.class).invoke(state, false);
            setSpell.invoke(state, 0, scroll(pet, "irons_spellbooks:heat_surge"));
            mode.invoke(state, 0, type.getField(attackMode).getInt(null));
            setSpell.invoke(state, 3, scroll(pet, "fairy_spellbook:life_link"));
            mode.invoke(state, 3, type.getField("MODE_SELF_BUFF").getInt(null));
            tick(level, pet, 4);
            assertEquals(-1, last.invoke(state), "Combat buff cast outside combat");

            long now = level.getGameTime();
            pet.setTarget(enemy);
            assertSame(enemy, pet.getTarget());
            next.invoke(state, now);
            if (attackMode.equals("MODE_MELEE")) {
                type.getMethod("setStance", int.class, long.class).invoke(state, type.getField("STANCE_DASH").getInt(null), now + 80);
            }
            tick(level, pet, 4);
            if (tame) {
                assertEquals(3, last.invoke(state), "Attack preempted Life Link");
                var session = type.getMethod("getContinuousCast").invoke(state);
                assertNotNull(session);
                assertEquals(pet.getUUID(), session.getClass().getMethod("getTargetUuid").invoke(session));
                assertEquals(true, ready.invoke(state, 0, now), "Unused attack entered cooldown");
                tick(level, pet, 48);
                var effect = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "life_link")).orElseThrow();
                assertTrue(pet.hasEffect(effect), "Life Link never reached caster");
                // Only the pet ticks in this callback. Advance its global cast gate, not the spell cooldown.
                next.invoke(state, now);
                tick(level, pet, 4);
            }
            assertEquals(false, ready.invoke(state, 3, now), "Buff did not enter cooldown");
            assertEquals(0, last.invoke(state), "Buff cooldown or failed pre-cast blocked attack");
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        } finally {
            pet.discard();
            enemy.discard();
        }
    }

    private static ItemStack scroll(TamableAnimal pet, String id) throws ReflectiveOperationException {
        // Use the installed scroll factory, including the relocated implementation bundled for Iron's 3.
        boolean modern = UniversalPackageTest.usesIron4();
        String base = "io.redspace.ironsspellbooks.";
        var registry = Class.forName(base + (modern ? "registries" : "api.registry") + ".SpellRegistry");
        var spell = registry.getMethod("getSpell", ResourceLocation.class).invoke(null, ResourceLocation.parse(id));
        var spellType = Class.forName(base + (modern ? "" : "api.") + "spells.AbstractSpell");
        var loadout = Class.forName(pet.getClass().getPackageName().replace(".entity", ".spell.FairyFeastLoadout"));
        var make = loadout.getDeclaredMethod("createScroll", spellType, int.class);
        make.setAccessible(true);
        return (ItemStack)make.invoke(null, spell, 1);
    }

    private static void tick(ServerLevel level, TamableAnimal pet, int count) {
        for (int tick = 0; tick < count; tick++) {
            pet.setNoAi(true);
            pet.setDeltaMovement(Vec3.ZERO);
            level.tickNonPassenger(pet);
        }
    }
}
