package fairyspellbook.test;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalYoruTest {
    @Test
    void yoruChangesPhaseAndTakesMoreHolyDamage(@Bot.Name("PhaseOwner") Bot bot) {
        bot.clearMessages();
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            long before = level.getDayTime();
            var first = fairy(level, "yoru");
            var second = fairy(level, "yoru");
            var victim = fairy(level, "yoru");
            var control = fairy(level, "luna");
            var caster = EntityType.IRON_GOLEM.create(level);
            assertNotNull(caster);
            try {
                int offset = 0;
                level.setDayTime(12999);
                for (var pet : List.of(first, second)) {
                    pet.tame(owner);
                    pet.setPos(owner.position().add(++offset, 1, 0));
                    pet.setNoGravity(true);
                    assertTrue(level.addFreshEntity(pet));
                    level.tickNonPassenger(pet);
                }
                checkBursts(first, new int[]{1, 1, 5});
                level.setDayTime(13000);
                level.tickNonPassenger(first);
                level.tickNonPassenger(second);
                checkBursts(first, new int[]{2, 3, 5});
                level.setDayTime(23000);
                assertTrue(first.hurt(level.damageSources().genericKill(), 1000));
                assertEquals(first.getMaxHealth(), first.getHealth());
                level.setDayTime(23001);
                level.tickNonPassenger(first);
                level.tickNonPassenger(second);
                assertTrue(second.hurt(level.damageSources().genericKill(), 1000));
                assertEquals(second.getMaxHealth() / 2, second.getHealth());

                DamageSource source = divineSmite(level, caster);
                float a = victim.getHealth(), b = control.getHealth();
                assertTrue(victim.hurt(source, 12));
                assertTrue(control.hurt(source, 12));
                a -= victim.getHealth();
                b -= control.getHealth();
                assertTrue(b > 0);
                assertEquals(b * 1.3F, a, 0.001F);
                victim.invulnerableTime = 0;
                assertTrue(victim.hurt(source, 1000));
                assertTrue(victim.isDeadOrDying());
            } finally {
                level.setDayTime(before);
                first.discard();
                second.discard();
                victim.discard();
                control.discard();
                caster.discard();
            }
        });
        var notices = bot.messages().stream().filter(message ->
            message.key().orElse("").startsWith("message.fairy_spellbook.yoru_")).toList();
        assertEquals(2, notices.size());
        assertEquals("message.fairy_spellbook.yoru_night", notices.get(0).key().orElseThrow());
        assertEquals("message.fairy_spellbook.yoru_day", notices.get(1).key().orElseThrow());
        for (var notice : notices) assertEquals(TextColor.fromLegacyFormat(ChatFormatting.RED),
            notice.text().getStyle().getColor());
    }

    @Test
    void newAndSavedYoruUseTheShorterMeleeList(@Bot.Name("YoruOwner") Bot bot) {
        bot.runOnServer(owner -> {
            var pet = fairy(owner.serverLevel(), "yoru");
            pet.tame(owner);
            var saved = pet.saveWithoutId(new CompoundTag());
            var old = saved.getCompound("FairyState");
            assertEquals(15, old.getInt("SpellSlotCount"));
            assertEquals(13, old.getInt("CombatSlotCount"));
            var modes = old.getIntArray("Modes");
            var spells = old.getList("Spells", Tag.TAG_COMPOUND);
            assertFalse(spells.getCompound(10).isEmpty(), "Missing final melee spell");
            // Restore a legacy layout with the previous extra melee slot and shifted modes.
            old.putInt("SpellSlotCount", 16);
            old.putInt("CombatSlotCount", 14);
            spells.add(9, new CompoundTag());
            int[] legacy = Arrays.copyOf(modes, 16);
            System.arraycopy(modes, 9, legacy, 10, modes.length - 9);
            old.putIntArray("Modes", legacy);
            var restored = fairy(owner.serverLevel(), "yoru");
            restored.load(saved);
            var state = restored.saveWithoutId(new CompoundTag()).getCompound("FairyState");
            assertEquals(owner.getUUID(), restored.getOwnerUUID());
            assertEquals(15, state.getInt("SpellSlotCount"));
            assertEquals(13, state.getInt("CombatSlotCount"));
            assertEquals(15, state.getList("Spells", Tag.TAG_COMPOUND).size());
            assertFalse(state.getList("Spells", Tag.TAG_COMPOUND).getCompound(10).isEmpty());
            assertArrayEquals(modes, state.getIntArray("Modes"));
        });
    }

    private static TamableAnimal fairy(Level level, String name) {
        var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", name));
        return assertInstanceOf(TamableAnimal.class, type.create(level));
    }

    private static void checkBursts(TamableAnimal pet, int[] expected) {
        try {
            var get = pet.getClass().getMethod("getCustomMultiCastConfig", String.class, int.class);
            for (var id : List.of("irons_spellbooks:blood_slash", "irons_spellbooks:blood_needles")) {
                assertArrayEquals(expected, (int[])get.invoke(pet, id, 1));
            }
            assertArrayEquals(new int[]{1, 2, 5}, (int[])get.invoke(pet, "irons_spellbooks:blood_step", 1));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    private static DamageSource divineSmite(Level level, Entity attacker) {
        try {
            boolean modern = UniversalPackageTest.usesIron4();
            var registry = Class.forName("io.redspace.ironsspellbooks." + (modern ? "registries" : "api.registry") + ".SpellRegistry");
            var spell = ((Supplier<?>)registry.getField("DIVINE_SMITE_SPELL").get(null)).get();
            return (DamageSource)(modern
                ? spell.getClass().getMethod("getDamageSource", Level.class, Entity.class, Entity.class).invoke(spell, level, attacker, attacker)
                : spell.getClass().getMethod("getDamageSource", Entity.class).invoke(spell, attacker));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }
}
