package fairyspellbook.test;

import java.util.List;
import java.util.UUID;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalLifeLinkTest {
    @Test
    void sharesAcrossLoadedChunksAndImmediatelyRechecksMembership(
            @Plot.Size(x = 96, y = 16, z = 16) Plot plot, @Bot.Name("LinkOwner") Bot bot) {
        plot.fill(46, 4, 6, 50, 4, 10, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(48, 5, 8));
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var link = BuiltInRegistries.MOB_EFFECT.getHolder(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "life_link"))
                .orElseThrow();
            var victim = assertInstanceOf(TamableAnimal.class, type.create(level));
            var ally = assertInstanceOf(TamableAnimal.class, type.create(level));
            var pets = List.of(victim, ally);
            try {
                victim.setPos(Vec3.atBottomCenterOf(plot.at(8, 6, 8)));
                ally.setPos(Vec3.atBottomCenterOf(plot.at(88, 6, 8)));
                for (var pet : pets) {
                    pet.tame(owner);
                    pet.setNoGravity(true);
                    level.getChunkAt(pet.blockPosition());
                    assertTrue(level.addFreshEntity(pet));
                    assertSame(pet, level.getEntity(pet.getId()));
                }
                assertEquals(80.0F, victim.distanceTo(ally));

                // Every change happens in one server callback, without waiting for an index refresh.
                assertTrue(victim.addEffect(new MobEffectInstance(link, 200)));
                hit(level, victim, ally, false);
                assertTrue(ally.addEffect(new MobEffectInstance(link, 200)));
                hit(level, victim, ally, true);
                ally.setOwnerUUID(UUID.randomUUID());
                hit(level, victim, ally, false);
                ally.setOwnerUUID(owner.getUUID());
                hit(level, victim, ally, true);
                assertTrue(ally.removeEffect(link));
                hit(level, victim, ally, false);
                assertTrue(ally.addEffect(new MobEffectInstance(link, 200)));
                hit(level, victim, ally, true);
                assertTrue(victim.removeEffect(link));
                hit(level, victim, ally, false);
                assertTrue(victim.addEffect(new MobEffectInstance(link, 200)));
                ally.discard();
                victim.invulnerableTime = 0;
                float before = victim.getHealth();
                assertTrue(victim.hurt(level.damageSources().magic(), 4));
                assertEquals(4.0F, before - victim.getHealth(), 0.001F, "Removed fairy still receives damage");
            } finally {
                pets.forEach(TamableAnimal::discard);
            }
        });
    }

    private static void hit(ServerLevel level, TamableAnimal victim, TamableAnimal ally, boolean linked) {
        victim.setHealth(victim.getMaxHealth());
        ally.setHealth(ally.getMaxHealth());
        victim.invulnerableTime = ally.invulnerableTime = 0;
        // Magic bypasses vanilla armor. Both recipients therefore use the same mitigation.
        assertTrue(victim.hurt(level.damageSources().magic(), 4));
        assertEquals(linked ? 2F : 4F, victim.getMaxHealth() - victim.getHealth(), 0.001F);
        assertEquals(linked ? 2F : 0F, ally.getMaxHealth() - ally.getHealth(), 0.001F);
        float after = ally.getHealth();
        assertFalse(victim.hurt(level.damageSources().magic(), 1));
        assertEquals(after, ally.getHealth(), "Invulnerability frames still transferred damage");
    }
}
