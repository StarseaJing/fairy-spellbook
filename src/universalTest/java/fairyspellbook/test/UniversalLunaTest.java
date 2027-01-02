package fairyspellbook.test;

import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalLunaTest {
    @Test
    void newAndSavedLunaUseMagicArrowWithoutAutoAttack(@Bot.Name("LunaOwner") Bot bot) {
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "luna"));
            var luna = assertInstanceOf(TamableAnimal.class, type.create(level));
            checkLoadout(luna);
            luna.tame(owner);
            var saved = luna.saveWithoutId(new CompoundTag());
            var oldState = saved.getCompound("FairyState");
            // Older worlds without Apprentice Codex have an empty first slot and auto-attack on.
            oldState.putBoolean("AutoAttack", true);
            oldState.getList("Spells", Tag.TAG_COMPOUND).set(0, new CompoundTag());
            var restored = assertInstanceOf(TamableAnimal.class, type.create(level));
            restored.load(saved);
            assertEquals(owner.getUUID(), restored.getOwnerUUID());
            checkLoadout(restored);
        });
    }

    private static void checkLoadout(TamableAnimal luna) {
        try {
            var state = luna.getClass().getMethod("getFairyState").invoke(luna);
            assertEquals(false, state.getClass().getMethod("isAutoAttackEnabled").invoke(state));
            assertEquals(17, state.getClass().getMethod("getSpellSlotCount").invoke(state));
            var scroll = state.getClass().getMethod("getSpell", int.class).invoke(state, 0);
            // The universal jar relocates the Iron's 3.x implementation.
            var caster = Class.forName(luna.getClass().getPackageName().replace(".entity", ".spell.FairySpellCaster"));
            var data = caster.getMethod("readScroll", ItemStack.class).invoke(null, scroll);
            assertNotNull(data);
            var spell = data.getClass().getMethod("getSpell").invoke(data);
            String idMethod = UniversalPackageTest.usesIron4() ? "getSkillId" : "getSpellId";
            assertEquals("irons_spellbooks:magic_arrow", spell.getClass().getMethod(idMethod).invoke(spell).toString());
            assertEquals(spell.getClass().getMethod("getMaxLevel").invoke(spell),
                data.getClass().getMethod("getLevel").invoke(data));
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }
}
