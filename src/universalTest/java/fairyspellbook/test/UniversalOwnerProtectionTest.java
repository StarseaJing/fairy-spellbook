package fairyspellbook.test;

import io.redspace.ironsspellbooks.entity.spells.acid_orb.AcidOrb;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import java.util.UUID;
import java.util.function.Supplier;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalOwnerProtectionTest {
    @Test
    void areaSpellsSkipOnlyTheOwner(@Plot.Size(24) Plot plot, @Bot.Name("SpellOwner") Bot bot) {
        plot.fill(1, 5, 1, 22, 5, 22, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(12, 6, 12));
        bot.runOnServer(owner -> {
            owner.setGameMode(GameType.SURVIVAL);
            var level = owner.serverLevel();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
            var other = EntityType.COW.create(level);
            assertNotNull(other);
            try {
                fairy.tame(owner);
                fairy.setNoGravity(true);
                fairy.setPos(Vec3.atBottomCenterOf(plot.at(13, 6, 12)));
                other.setPos(Vec3.atBottomCenterOf(plot.at(14, 6, 12)));
                assertTrue(level.addFreshEntity(fairy));
                assertTrue(level.addFreshEntity(other));
                owner.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 73));
                int fire = owner.getRemainingFireTicks();
                float health = owner.getHealth();
                cast(level, fairy, "HEAT_SURGE_SPELL");
                cast(level, fairy, "FROSTWAVE_SPELL");
                assertEquals(fire, owner.getRemainingFireTicks(), "Owner ignited");
                assertEquals(health, owner.getHealth(), "Owner hurt");
                assertFalse(owner.hasEffect(MobEffectRegistry.REND));
                assertFalse(owner.hasEffect(MobEffectRegistry.CHILLED));
                assertEquals(73, owner.getEffect(MobEffects.WEAKNESS).getDuration());
                assertTrue(other.hasEffect(MobEffectRegistry.REND), "Heat Surge missed the control");
                assertTrue(other.hasEffect(MobEffectRegistry.CHILLED), "Frostwave missed the control");
                assertTrue(other.getRemainingFireTicks() > 0, "Heat Surge did not ignite the control");
                other.removeEffect(MobEffectRegistry.REND);
                new Splash(level, fairy).hit(fairy.position().add(0, 0.5, 0));
                assertFalse(owner.hasEffect(MobEffectRegistry.REND), "Acid splash hit the owner");
                assertTrue(other.hasEffect(MobEffectRegistry.REND), "Acid splash missed the control");
                fairy.setOwnerUUID(UUID.randomUUID());
                cast(level, fairy, "HEAT_SURGE_SPELL");
                assertTrue(owner.hasEffect(MobEffectRegistry.REND) && owner.getRemainingFireTicks() > 0,
                    "Unrelated players must not receive protection");
            } finally {
                other.discard();
                fairy.discard();
            }
        });
    }

    private static final class Splash extends AcidOrb {
        Splash(ServerLevel level, LivingEntity caster) {
            super(level, caster);
            try {
                boolean modern = UniversalPackageTest.usesIron4();
                AcidOrb.class.getMethod(modern ? "setEffectAmplifier" : "setRendLevel", int.class).invoke(this, 1);
                AcidOrb.class.getMethod(modern ? "setEffectDuration" : "setRendDuration", int.class).invoke(this, 80);
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        }

        void hit(Vec3 position) {
            setPos(position);
            super.onHit(new BlockHitResult(position, Direction.UP, BlockPos.containing(position), false));
        }
    }

    // The packaged 3.x implementation is relocated. Use the installed spell and its real cast parameters.
    private static void cast(ServerLevel level, TamableAnimal caster, String field) {
        try {
            String base = "io.redspace.ironsspellbooks.";
            if (UniversalPackageTest.usesIron4()) {
                Object spell = ((Supplier<?>)Class.forName(base + "registries.SpellRegistry").getField(field).get(null)).get();
                var helper = Class.forName("cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster");
                var build = helper.getDeclaredMethod("buildContext", caster.getClass(), Class.forName(base + "spells.AbstractSpell"),
                    int.class, LivingEntity.class);
                build.setAccessible(true);
                Object context = build.invoke(null, caster, spell, 2, null);
                spell.getClass().getMethod("onCast", ServerLevel.class, build.getReturnType()).invoke(spell, level, context);
            } else {
                Object spell = ((Supplier<?>)Class.forName(base + "api.registry.SpellRegistry").getField(field).get(null)).get();
                var source = Class.forName(base + "api.spells.CastSource");
                var data = Class.forName(base + "api.magic.MagicData");
                spell.getClass().getMethod("onCast", Level.class, int.class, LivingEntity.class, source, data)
                    .invoke(spell, level, 2, caster, source.getField("MOB").get(null), data.getConstructor(boolean.class).newInstance(true));
            }
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(field, error);
        }
    }
}
