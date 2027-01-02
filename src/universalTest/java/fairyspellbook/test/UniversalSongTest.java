package fairyspellbook.test;

import java.lang.reflect.Method;
import java.util.List;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalSongTest {
    @Test
    void stopAndSaveOnlyWithdrawTheSongsOwnEffects(@Plot.Size(24) Plot plot, @Bot.Name("SongTester") Bot bot) {
        plot.fill(1, 5, 1, 22, 5, 22, Blocks.STONE);
        bot.moveTo(plot.dimension(), plot.at(10, 6, 10));
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var singer = assertInstanceOf(TamableAnimal.class, type.create(level));
            var wolf = EntityType.WOLF.create(level);
            var control = EntityType.WOLF.create(level);
            assertNotNull(wolf);
            assertNotNull(control);
            try {
                int offset = 1;
                for (var pet : List.of(singer, wolf, control)) {
                    pet.tame(owner);
                    pet.setPos(owner.position().add(offset++, 0, 0));
                    assertTrue(level.addFreshEntity(pet));
                }

                String manager = singer.getClass().getPackageName().replace(".entity", ".spell.FairyLivingSongManager");
                Method start = Class.forName(manager).getMethod("startSong", ServerLevel.class, ServerPlayer.class, List.class, int.class);
                Method stop = Class.forName(manager).getMethod("stopSong", ServerPlayer.class);
                try {
                    owner.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 70, 0, true, false, false));
                    wolf.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, -1));
                    singer.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 10));
                    assertEquals(true, start.invoke(null, level, owner, List.of(singer), 1));
                    assertTrue(owner.getEffect(MobEffects.NIGHT_VISION).isInfiniteDuration());
                    assertTrue(control.getEffect(MobEffects.NIGHT_VISION).isInfiniteDuration());
                    assertEquals(10, singer.getEffect(MobEffects.REGENERATION).getAmplifier());
                    var unloaded = EntityType.WOLF.create(level);
                    assertNotNull(unloaded);
                    unloaded.load(control.saveWithoutId(new CompoundTag()));
                    var saved = unloaded.getEffect(MobEffects.NIGHT_VISION);
                    assertTrue(saved == null || saved.getDuration() == 0);
                    for (int i = 0; i < 5; i++) owner.getEffect(MobEffects.NIGHT_VISION).tick(owner, () -> {});
                    stop.invoke(null, owner);
                    assertFalse(control.hasEffect(MobEffects.NIGHT_VISION));
                    assertTrue(wolf.getEffect(MobEffects.NIGHT_VISION).isInfiniteDuration());
                    var prior = owner.getEffect(MobEffects.NIGHT_VISION);
                    assertEquals(65, prior.getDuration());
                    assertTrue(prior.isAmbient());
                    assertFalse(prior.showIcon());
                    assertEquals(10, singer.getEffect(MobEffects.REGENERATION).getAmplifier());

                    // Vanilla usually merges these effects into the existing object.
                    singer.removeEffect(MobEffects.REGENERATION);
                    singer.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 250, 1));
                    assertEquals(true, start.invoke(null, level, owner, List.of(singer), 1));
                    assertEquals(9, singer.getEffect(MobEffects.REGENERATION).getAmplifier());
                    singer.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 11));
                    control.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 300));
                    for (int i = 0; i < 3; i++) {
                        singer.getEffect(MobEffects.REGENERATION).tick(singer, () -> {});
                        control.getEffect(MobEffects.NIGHT_VISION).tick(control, () -> {});
                    }
                    stop.invoke(null, owner);
                    assertEquals(297, control.getEffect(MobEffects.NIGHT_VISION).getDuration());
                    assertEquals(11, singer.getEffect(MobEffects.REGENERATION).getAmplifier());
                    assertEquals(97, singer.getEffect(MobEffects.REGENERATION).getDuration());
                    // A stronger, shorter effect expires into the original weaker one after the song has stopped.
                    for (int i = 0; i < 97; i++) singer.getEffect(MobEffects.REGENERATION).tick(singer, () -> {});
                    assertEquals(1, singer.getEffect(MobEffects.REGENERATION).getAmplifier());
                    assertEquals(150, singer.getEffect(MobEffects.REGENERATION).getDuration());
                } finally {
                    stop.invoke(null, owner);
                }
            } catch (ReflectiveOperationException ex) {
                throw new AssertionError(ex);
            } finally {
                owner.removeEffect(MobEffects.NIGHT_VISION);
                singer.discard();
                wolf.discard();
                control.discard();
            }
        });
    }
}
