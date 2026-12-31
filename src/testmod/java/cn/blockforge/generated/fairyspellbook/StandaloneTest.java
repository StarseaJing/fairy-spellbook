package cn.blockforge.generated.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.client.FairyBoxScreen;
import cn.blockforge.generated.fairyspellbook.client.FairyAnimations;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import cn.blockforge.generated.fairyspellbook.spell.FairyScrolls;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellData;
import io.redspace.ironsspellbooks.particle.FireParticle;
import io.redspace.ironsspellbooks.particle.SnowDustParticle;
import io.redspace.ironsspellbooks.registries.SpellRegistry;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.skillcasting.animation.AnimationHolder;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.cast.CastType;
import io.redspace.skillcasting.cast.EntityCasterRef;
import io.redspace.skillcasting.cast.SkillcastingData;
import io.redspace.skillcasting.cast.SkillcastingManager;
import io.redspace.skillcasting.registry.SkillcastingComponentTypes;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import io.redspace.skillcasting.summon.ISummon;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.Path;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.particle.Particle;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Scene("fairy_spellbook_client")
class StandaloneTest {
   @Test void onlyTemporaryEntitiesImplementIronSummonRecall() {
      assertTrue(ISummon.class.isAssignableFrom(SummonedFairyEntity.class));
      assertTrue(ISummon.class.isAssignableFrom(SummonedCirnoEntity.class));
      assertFalse(ISummon.class.isAssignableFrom(TamableFairyEntity.class));
      assertFalse(ISummon.class.isAssignableFrom(CirnoEntity.class));
   }

   @Test void entityRenderersLoad(Game game) {
      var client = Minecraft.getInstance();
      assertTrue(client.submit(() -> {
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(client.level);
         var cirno = FairySpellbook.CIRNO.get().create(client.level);
         var luna = FairySpellbook.LUNA.get().create(client.level);
         assertNotNull(luna);
         var lunaRenderer = assertInstanceOf(cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer.class,
            client.getEntityRenderDispatcher().getRenderer(luna));
         assertEquals("fairy_spellbook:textures/entity/maid_fairy/luna.png", lunaRenderer.getTextureLocation(luna).toString());
         var yoru = FairySpellbook.YORU.get().create(client.level);
         assertNotNull(yoru);
         var yoruRenderer = assertInstanceOf(cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer.class,
            client.getEntityRenderDispatcher().getRenderer(yoru));
         assertEquals("fairy_spellbook:textures/entity/maid_fairy/yoru.png", yoruRenderer.getTextureLocation(yoru).toString());
         return client.getEntityRenderDispatcher().getRenderer(fairy)
            instanceof cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer
            && client.getEntityRenderDispatcher().getRenderer(cirno)
            instanceof cn.blockforge.generated.fairyspellbook.client.CirnoRenderer;
      }).join());
   }

   @Test void yoruRevivalOutlineReachesTheClientAndExpires(Game game) {
      var client = Minecraft.getInstance();
      var entityId = new AtomicInteger();
      game.runOnServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         var level = player.serverLevel();
         var yoru = FairySpellbook.YORU.get().create(level);
         assertNotNull(yoru);
         yoru.setPos(player.position().add(3, 1, 0));
         yoru.setNoAi(true);
         yoru.setNoGravity(true);
         assertTrue(level.addFreshEntity(yoru));
         entityId.set(yoru.getId());
         assertTrue(yoru.hurt(level.damageSources().genericKill(), 1000));
         assertTrue(yoru.isAlive());
      });
      try {
         game.ticks(15);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertTrue(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFF0000, yoru.getTeamColor());
         }).join();

         game.ticks(100);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertTrue(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFF0000, yoru.getTeamColor());
         }).join();

         game.ticks(100);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertFalse(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFFFFFF, yoru.getTeamColor());
         }).join();
      } finally {
         game.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var yoru = player.serverLevel().getEntity(entityId.get());
            if (yoru != null) yoru.discard();
         });
      }
   }

   @Test void fairyCastAnimationsFollowSpellPhases(Game game) {
      var client = Minecraft.getInstance();
      var fairy = game.onServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         var entity = FairySpellbook.TAMABLE_FAIRY.get().create(player.serverLevel());
         assertNotNull(entity);
         entity.setPos(player.position().add(3, 1, 0));
         entity.setNoGravity(true);
         entity.setNoAi(true);
         assertTrue(player.serverLevel().addFreshEntity(entity));
         return entity;
      });
      try {
         game.await().within(50).until(() ->
            client.submit(() -> client.level.getEntity(fairy.getId()) instanceof TamableFairyEntity).join());
         for (var test : List.of(
            new CastAnimationCase(SpellRegistry.MAGIC_MISSILE_SPELL.get(), null, "instant_projectile"),
            new CastAnimationCase(SpellRegistry.BLOOD_SLASH_SPELL.get(), null, "instant_slash"),
            new CastAnimationCase(SpellRegistry.FIREBALL_SPELL.get(), "long_cast", "long_cast_finish"),
            new CastAnimationCase(SpellRegistry.CONE_OF_COLD_SPELL.get(), "continuous_thrust", null),
            new CastAnimationCase(SpellRegistry.FLAMING_STRIKE_SPELL.get(), "horizontal_slash_one_handed", "horizontal_slash_one_handed"),
            new CastAnimationCase(SpellRegistry.THROW_SPELL.get(), "throw_item", "throw_item")
         )) {
            game.runOnServer(server -> {
               var state = fairy.getFairyState();
               var stack = new ItemStack(ItemRegistry.SCROLL.get());
               FairyScrolls.set(test.spell(), 1, stack);
               state.setSpell(0, stack);
               state.setSlotMode(0, FairyState.MODE_RANGED);
               fairy.stopCastAnimation();
               var outcome = FairySpellCaster.cast(fairy, state, 0, new FairySpellData(test.spell(), 1), null, false);
               if (test.start() != null) {
                  assertEquals(FairySpellCaster.CastOutcome.CONTINUOUS_STARTED, outcome);
                  assertEquals("irons_spellbooks:" + test.start(), fairy.getCastAnimation().getString("Clip"));
               }
               if (test.start() != null && test.finish() == null) {
                  FairySpellCaster.interruptContinuousCast(fairy, state, fairy.level().getGameTime());
               } else {
                  int remaining = state.isContinuousCasting() ? state.getContinuousCast().getRemainingCastTicks() : 0;
                  for (int i = 0; i < remaining; i++) {
                     FairySpellCaster.tickContinuousCast(fairy, state, (ServerLevel) fairy.level());
                  }
               }
               if (test.finish() == null) {
                  assertTrue(fairy.getCastAnimation().isEmpty());
               } else {
                  assertEquals("irons_spellbooks:" + test.finish(), fairy.getCastAnimation().getString("Clip"));
                  assertFalse(fairy.getCastAnimation().getBoolean("Timed"));
               }
            });
            if (test.finish() != null) {
               game.await().within(20).as(test.spell().getSkillId() + " plays " + test.finish()).until(() -> client.submit(() -> {
                  var observed = (TamableFairyEntity) client.level.getEntity(fairy.getId());
                  return observed != null && observed.getCastAnimation().getString("Clip").equals("irons_spellbooks:" + test.finish())
                     && FairyAnimations.castFrame(observed, 0) != null;
               }).join());
            }
         }
      } finally {
         game.runOnServer(server -> fairy.discard());
      }
   }

   private record CastAnimationCase(AbstractSpell spell, String start, String finish) {}

   @Test void everyRegisteredIronSpellAnimationResolvesOnFairy() {
      var client = Minecraft.getInstance();
      client.submit(() -> {
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(client.level);
         assertNotNull(fairy);
         var caster = new EntityCasterRef(fairy);
         var clips = new HashSet<ResourceLocation>();
         var types = java.util.EnumSet.noneOf(CastType.class);
         for (var spell : SpellRegistry.getAllSpells()) {
            if (!Set.of("irons_spellbooks", FairySpellbook.MOD_ID).contains(spell.getSkillId().getNamespace())) continue;
            var context = SkillcastingManager.buildCastContext(caster, spell.holder(), 1, CastSource.EMPTY);
            types.add(spell.getCastType());
            for (var stage : List.of(SkillcastingComponentTypes.CAST_START_ANIMATION, SkillcastingComponentTypes.CAST_FINISH_ANIMATION)) {
               var holder = context.getOrNull(stage);
               if (holder == null || holder.getType() != AnimationHolder.Type.ANIMATION) continue;
               var clip = holder.getAnimation().orElseThrow();
               var file = holder.getGeoFileResource().orElseThrow();
               fairy.showCastClip(clip, file, true);
               var frame = FairyAnimations.castFrame(fairy, 0);
               assertNotNull(frame, () -> spell.getSkillId() + " missing " + clip);
               assertFalse(frame.animation().bones.isEmpty(), () -> clip + " has no readable bone channels");
               clips.add(clip);
            }
         }
         assertEquals(java.util.EnumSet.allOf(CastType.class), types);
         for (String path : List.of("instant_projectile", "instant_slash", "long_cast", "long_cast_finish",
            "continuous_thrust", "throw_item", "continuous_thrust_one_handed", "kneeling_prayer", "self_cast_two_hands")) {
            assertTrue(clips.contains(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", path)), path);
         }
      }).join();
   }

   @Test void continuousFairySpellsSpawnTheirOriginalParticles(Game game) {
      var client = Minecraft.getInstance();
      var cases = List.of(
         new BreathSpellCase(SpellRegistry.CONE_OF_COLD_SPELL.get(), SnowDustParticle.class, true),
         new BreathSpellCase(SpellRegistry.FIRE_BREATH_SPELL.get(), FireParticle.class, false)
      );
      for (var test : cases) {
         var entities = game.onServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var level = player.serverLevel();
            var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
            var target = EntityType.IRON_GOLEM.create(level);
            assertNotNull(fairy);
            assertNotNull(target);
            fairy.setPos(player.position().add(3, 1, 0));
            fairy.setOwnerUUID(player.getUUID());
            fairy.setTame(true, false);
            target.setPos(player.position().add(3, 1, 4));
            target.setNoAi(true);
            target.setNoGravity(true);
            target.setInvulnerable(true);
            assertTrue(level.addFreshEntity(fairy));
            assertTrue(level.addFreshEntity(target));
            return new BreathSpellEntities(fairy, target);
         });

         try {
            game.await().within(50).as("Client tracks the fairy").until(() ->
               client.submit(() -> client.level.getEntity(entities.fairy().getId()) instanceof TamableFairyEntity).join());
            game.runOnServer(server -> {
               var fairy = entities.fairy();
               var data = new FairySpellData(test.spell(), 3);
               var stack = new ItemStack(ItemRegistry.SCROLL.get());
               FairyScrolls.set(data.getSpell(), data.getLevel(), stack);
               var state = fairy.getFairyState();
               state.setSpell(0, stack);
               state.setSlotMode(0, FairyState.MODE_RANGED);
               assertTrue(fairy.respondToAttack(entities.target()));
               assertEquals(FairySpellCaster.CastOutcome.CONTINUOUS_STARTED,
                  FairySpellCaster.cast(fairy, state, 0, data, entities.target(), false));
            });

            game.await().within(60).as(test.spell().getSkillId() + " particles reach the client").until(() -> client.submit(() -> {
               var fairy = client.level.getEntity(entities.fairy().getId());
               if (fairy == null) return false;
               var cast = SkillcastingData.get(fairy).getActiveCast();
               if (cast == null || cast.context().skill().value() != test.spell()) return false;
               var area = fairy.getBoundingBox().inflate(10);
               var found = new AtomicBoolean();
               client.particleEngine.iterateParticles(particle -> {
                  if (test.particleType().isInstance(particle) && area.intersects(particle.getBoundingBox())) found.set(true);
               });
               return found.get();
            }).join());

            if (test.interrupt()) {
               game.runOnServer(server -> {
                  var fairy = entities.fairy();
                  FairySpellCaster.interruptContinuousCast(fairy, fairy.getFairyState(), fairy.level().getGameTime());
               });
            }
            game.await().within(120).as(test.spell().getSkillId() + " stops on the client").until(() -> client.submit(() -> {
               var fairy = client.level.getEntity(entities.fairy().getId());
               return fairy != null && !SkillcastingData.get(fairy).isCasting();
            }).join());
            game.runOnServer(server -> assertFalse(entities.fairy().getFairyState().isContinuousCasting()));
         } finally {
            game.runOnServer(server -> {
               entities.fairy().discard();
               entities.target().discard();
            });
         }
      }
   }

   private record BreathSpellCase(AbstractSpell spell, Class<? extends Particle> particleType, boolean interrupt) {}
   private record BreathSpellEntities(TamableFairyEntity fairy, IronGolem target) {}

   @Test void fairyBoxRendersStoredFairyPreview(Game game) {
      var client = Minecraft.getInstance();
      ItemStack previous = client.submit(() -> {
         var player = client.player;
         assertNotNull(player);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(client.level);
         assertNotNull(fairy);
         fairy.setOwnerUUID(player.getUUID());
         fairy.setTame(true, false);
         fairy.setCustomName(Component.literal("Maid Fairy"));
         var box = new ItemStack(FairySpellbook.FAIRY_BOX.get());
         assertTrue(FairyBoxData.storeFairy(box, fairy, client.level.getGameTime()));
         var held = player.getMainHandItem();
         player.setItemInHand(InteractionHand.MAIN_HAND, box);
         FairyBoxScreen.open(InteractionHand.MAIN_HAND);
         return held;
      }).join();
      try {
         game.ticks(10);
         client.submit(() -> {
            assertInstanceOf(FairyBoxScreen.class, client.screen);
            String snapshot = System.getProperty("fairySpellbook.qa.screenshot");
            if (snapshot != null) {
               try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                  image.writeToFile(Path.of(snapshot));
               } catch (java.io.IOException error) {
                  throw new java.io.UncheckedIOException(error);
               }
            }
         }).join();
      } finally {
         client.submit(() -> {
            client.setScreen(null);
            client.player.setItemInHand(InteractionHand.MAIN_HAND, previous);
         }).join();
      }
   }

   @Test void maidSpellProviderSkipsOnlyLivingSong() throws ReflectiveOperationException {
      assumeTrue(ModList.get().isLoaded("touhou_little_maid_spell"));
      var providerType = Class.forName("com.github.yimeng261.maidspell.spell.providers.IronsSpellbooksProvider");
      var provider = providerType.getConstructor().newInstance();
      var collect = providerType.getDeclaredMethod("collectSpellFromSingleSpellBook", ItemStack.class, EntityMaid.class);
      collect.setAccessible(true);

      var song = new ItemStack(ItemRegistry.SCROLL.get());
      FairyScrolls.set(FairySpellbook.LIVING_SONG_SPELL.get(), 1, song);
      assertEquals(List.of(), collect.invoke(provider, song, null));

      var ordinary = new ItemStack(ItemRegistry.SCROLL.get());
      FairyScrolls.set(FairySpellbook.FAIRY_BLESSING_SPELL.get(), 1, ordinary);
      var slots = (List<?>) collect.invoke(provider, ordinary, null);
      assertEquals(1, slots.size());
      var slot = (io.redspace.skillcasting.container.SkillSlot) slots.getFirst();
      assertEquals(FairySpellbook.FAIRY_BLESSING_SPELL.get(), slot.getSkill());
      assertEquals(1, slot.getLevel());
   }
}
