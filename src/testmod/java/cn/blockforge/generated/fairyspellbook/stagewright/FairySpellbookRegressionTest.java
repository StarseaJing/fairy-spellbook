package cn.blockforge.generated.fairyspellbook.stagewright;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongManager;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.List;
import java.util.UUID;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class FairySpellbookRegressionTest {
   @Test
   void recipesAdvancementsAndStructureLoad(Game game) {
      game.onServer(server -> {
         for (String recipe : List.of("arcane_candy", "fairy_dismiss_book", "altar/fairy_box")) {
            assertTrue(server.getRecipeManager().byKey(id(recipe)).isPresent(), recipe);
         }
         for (String advancement : List.of("cirno_encounter", "ice_fairy", "fairy_contract", "fairy_snack")) {
            assertNotNull(server.getAdvancements().get(id(advancement)), advancement);
         }
         var structure = server.registryAccess().registryOrThrow(Registries.STRUCTURE).get(id("bloomwood_cottage"));
         assertNotNull(structure);
         assertEquals(4, structure.biomes().size());
         var lootTables = server.reloadableRegistries().getKeys(Registries.LOOT_TABLE);
         assertTrue(lootTables.contains(id("chests/bloomwood_cottage_asset")));
         assertTrue(lootTables.contains(id("chests/bloomwood_cottage_snack")));
         return true;
      });
   }

   @Test
   void cirnoFinishesAndInterruptsIcicleMulticastOnDedicatedServer(Game game, @Plot.Size(16) Plot plot) {
      game.runOnServer(server -> {
         assertTrue(server.isDedicatedServer());
         assertThrows(NoSuchMethodException.class, () -> PlayerRecasts.class.getDeclaredMethod("removeRecast", String.class));
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var cirno = FairySpellbook.CIRNO.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(cirno);
         assertNotNull(target);
         cirno.setPos(Vec3.atBottomCenterOf(plot.at(4, 5, 4)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(8, 5, 4)));
         assertTrue(level.addFreshEntity(cirno));
         assertTrue(level.addFreshEntity(target));
         try {
            var state = cirno.getFairyState();
            var spell = SpellRegistry.ICICLE_SPELL.get();
            var data = new SpellData(spell, 1);
            var scroll = new ItemStack(ItemRegistry.SCROLL.get());
            ISpellContainer.createScrollContainer(spell, 1, scroll);
            state.setSpell(0, scroll);
            state.setSlotMode(0, FairyState.MODE_RANGED);

            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(cirno, state, 0, data, target, false));
            int remaining = state.getMultiCast().getRemainingSegments();
            long now = level.getGameTime();
            for (int i = remaining; i > 0; i--) {
               var session = state.getMultiCast();
               assertNotNull(session);
               assertEquals(i, session.getRemainingSegments());
               session.setNextSegmentAt(now);
               FairySpellCaster.tickMultiCast(cirno, state, level);
            }
            assertFalse(state.isMultiCasting());
            assertTrue(state.getSpellReadyAt(0) > now);

            state.setSpellCooldown(0, 0, 0);
            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(cirno, state, 0, data, target, false));
            FairySpellCaster.interruptMultiCast(cirno, state, now);
            assertFalse(state.isMultiCasting());
            assertTrue(state.getSpellReadyAt(0) > now);
         } finally {
            cirno.discard();
            target.discard();
         }
      });
   }

   @Test
   void dismissalBookRejectsOtherPlayers(Game game, @Bot.Name("FairyOwner") Bot owner, @Bot.Name("FairyVisitor") Bot visitor) {
      visitor.clearMessages();
      game.runOnServer(server -> {
         var ownerPlayer = server.getPlayerList().getPlayerByName(owner.name());
         var visitorPlayer = server.getPlayerList().getPlayerByName(visitor.name());
         assertNotNull(ownerPlayer);
         assertNotNull(visitorPlayer);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(ownerPlayer.serverLevel());
         assertNotNull(fairy);
         fairy.setPos(ownerPlayer.position());
         fairy.setOwnerUUID(ownerPlayer.getUUID());
         fairy.setTame(true, false);
         var ownerHeld = ownerPlayer.getMainHandItem();
         var visitorHeld = visitorPlayer.getMainHandItem();
         try {
            visitorPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.FAIRY_DISMISS_BOOK.get()));
            assertTrue(fairy.mobInteract(visitorPlayer, InteractionHand.MAIN_HAND).consumesAction());
            assertTrue(fairy.isTame());
            assertEquals(ownerPlayer.getUUID(), fairy.getOwnerUUID());

            ownerPlayer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.FAIRY_DISMISS_BOOK.get()));
            assertTrue(fairy.mobInteract(ownerPlayer, InteractionHand.MAIN_HAND).consumesAction());
            assertFalse(fairy.isTame());
            assertNull(fairy.getOwnerUUID());
         } finally {
            ownerPlayer.setItemInHand(InteractionHand.MAIN_HAND, ownerHeld);
            visitorPlayer.setItemInHand(InteractionHand.MAIN_HAND, visitorHeld);
            fairy.discard();
         }
      });
      assertTrue(visitor.messages().stream()
         .anyMatch(message -> message.key().filter("message.fairy_spellbook.dismiss_not_owner"::equals).isPresent()));
   }

   @Test
   void livingSongScrollCannotBeCastDirectly(@Bot.Name("FairySinger") Bot bot) {
      bot.clearMessages();
      bot.runOnServer(player -> {
         var spell = FairySpellbook.LIVING_SONG_SPELL.get();
         var scroll = new ItemStack(ItemRegistry.SCROLL.get());
         ISpellContainer.createScrollContainer(spell, 1, scroll);
         var held = player.getMainHandItem();
         try {
            player.setItemInHand(InteractionHand.MAIN_HAND, scroll);
            var result = scroll.use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            assertEquals(InteractionResult.FAIL, result.getResult());
            assertFalse(MagicData.getPlayerMagicData(player).isCasting());
            assertSame(scroll, player.getMainHandItem());
            assertEquals(1, scroll.getCount());
            assertSame(spell, ISpellContainer.get(scroll).getSpellAtIndex(0).getSpell());
         } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
         }
      });
      assertTrue(bot.messages().stream()
         .anyMatch(message -> message.key().filter("message.fairy_spellbook.living_song_scroll_disabled"::equals).isPresent()));
   }

   @Test
   void livingSongStillStartsAndStopsFromSpellbook(@Bot.Name("SongBookCaster") Bot bot) {
      bot.runOnServer(player -> {
         var level = player.serverLevel();
         var singer = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(singer);
         singer.setPos(player.position());
         singer.setOwnerUUID(player.getUUID());
         singer.setTame(true, false);
         assertTrue(level.addFreshEntity(singer));
         var spell = FairySpellbook.LIVING_SONG_SPELL.get();
         var magic = MagicData.getPlayerMagicData(player);
         var maxMana = player.getAttribute(AttributeRegistry.MAX_MANA);
         assertNotNull(maxMana);
         double previousMaxMana = maxMana.getBaseValue();
         float mana = magic.getMana();
         try {
            int cost = spell.getManaCost(1);
            maxMana.setBaseValue(Math.max(previousMaxMana, cost));
            magic.setMana(cost);
            var firstCast = spell.canBeCastedBy(1, CastSource.SPELLBOOK, magic, player);
            assertTrue(firstCast.isSuccess(), () -> String.valueOf(firstCast.message));
            assertTrue(spell.checkPreCastConditions(level, 1, player, magic));
            spell.castSpell(level, 1, player, CastSource.SPELLBOOK, true);
            assertTrue(FairyLivingSongManager.hasSession(player.getUUID()));
            assertTrue(magic.getPlayerRecasts().hasRecastForSpell(spell));

            assertTrue(spell.canBeCastedBy(1, CastSource.SPELLBOOK, magic, player).isSuccess());
            spell.castSpell(level, 1, player, CastSource.SPELLBOOK, true);
            assertFalse(FairyLivingSongManager.hasSession(player.getUUID()));
            assertFalse(magic.getPlayerRecasts().hasRecastForSpell(spell));
         } finally {
            FairyLivingSongManager.stopSong(player);
            maxMana.setBaseValue(previousMaxMana);
            magic.setMana(mana);
            singer.discard();
         }
      });
   }

   @Test
   void perfectFreezeDamagesAndProtectsItsIceTomb(Game game, @Plot.Size(48) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var caster = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(caster);
         assertNotNull(target);
         caster.setPos(Vec3.atBottomCenterOf(plot.at(18, 5, 18)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(21, 5, 18)));
         assertTrue(level.addFreshEntity(caster));
         assertTrue(level.addFreshEntity(target));
         try {
            float before = target.getHealth();
            FairySpellbook.PERFECT_FREEZE_SPELL.get().onCast(level, 2, caster, CastSource.MOB, new MagicData(true));
            assertTrue(target.getHealth() < before);
            var debuff = target.getEffect(FairySpellbook.FROST_VULNERABILITY_EFFECT);
            assertNotNull(debuff);
            assertEquals(1, debuff.getAmplifier());
            var tomb = assertInstanceOf(IceTombEntity.class, target.getVehicle());
            assertFalse(tomb.hurt(level.damageSources().mobAttack(caster), 100));
            assertSame(tomb, target.getVehicle());
            tomb.discard();
         } finally {
            target.discard();
            caster.discard();
         }
      });
   }

   @Test
   void cottageFairyWandersFromPlacedPosition(Game game, @Plot.Size(32) Plot plot) {
      game.onServer(server -> {
         var level = server.overworld();
         var start = plot.at(2, 1, 2);
         var template = level.getStructureManager().get(id("bloomwood_cottage")).orElseThrow();
         assertTrue(template.placeInWorld(level, start, start, new StructurePlaceSettings(), level.random, 2));
         var fairies = level.getEntitiesOfClass(TamableFairyEntity.class,
            new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(start.offset(13, 17, 12))));
         assertEquals(1, fairies.size());
         var fairy = fairies.getFirst();
         assertFalse(fairy.isTame());
         assertTrue(fairy.isFairyWandering());
         assertEquals(10, fairy.getFairyState().getWanderRadius());
         assertEquals(fairy.position(), fairy.getFairyState().getWanderCenter());
         var scroll = ISpellContainer.get(fairy.getFairyState().getSpell(5));
         assertNotNull(scroll);
         assertEquals(3, scroll.getSpellAtIndex(0).getLevel());
         assertEquals("irons_spellbooks:heal", scroll.getSpellAtIndex(0).getSpell().getSpellId());
         var stored = new CompoundTag();
         assertTrue(fairy.save(stored));
         var copy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(copy);
         copy.load(stored);
         assertEquals(fairy.getFairyState().getWanderCenter(), copy.getFairyState().getWanderCenter());
         fairy.discard();
         return true;
      });
   }

   @Test
   void cirnoMovesAtHalfSpeedWhileChantingPerfectFreeze(Game game, @Plot.Size(16) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var cirno = FairySpellbook.CIRNO.get().create(level);
         assertNotNull(cirno);
         Vec3 origin = Vec3.atBottomCenterOf(plot.at(4, 6, 4));
         Vec3 step = new Vec3(0.25, 0.0, 0.125);
         cirno.setPos(origin);
         cirno.move(MoverType.SELF, step);
         assertEquals(origin.add(step), cirno.position());

         cirno.setPos(origin);
         var freeze = new SpellData(FairySpellbook.PERFECT_FREEZE_SPELL.get(), 1);
         cirno.getFairyState().setContinuousCast(new FairyState.ContinuousCastSession(0, freeze, null, false));
         cirno.move(MoverType.SELF, step);
         assertEquals(origin.add(step.scale(0.5)), cirno.position());

         cirno.setPos(origin);
         cirno.getFairyState().setContinuousCast(null);
         cirno.move(MoverType.SELF, step);
         assertEquals(origin.add(step), cirno.position());
      });
   }

   @Test
   void lifeLinkSharesOnlyDamageThatPassesInvulnerabilityFrames(Game game, @Plot.Size(16) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var owner = UUID.randomUUID();
         var first = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         var second = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(first);
         assertNotNull(second);
         for (var fairy : List.of(first, second)) {
            fairy.setOwnerUUID(owner);
            fairy.setTame(true, false);
            fairy.addEffect(new MobEffectInstance(FairySpellbook.LIFE_LINK_EFFECT, 200));
         }
         first.setPos(Vec3.atBottomCenterOf(plot.at(4, 5, 4)));
         second.setPos(Vec3.atBottomCenterOf(plot.at(7, 5, 4)));
         assertTrue(level.addFreshEntity(first));
         assertTrue(level.addFreshEntity(second));
         try {
            float firstBefore = first.getHealth();
            float secondBefore = second.getHealth();
            assertTrue(first.hurt(level.damageSources().generic(), 4));
            assertTrue(first.getHealth() < firstBefore);
            assertTrue(second.getHealth() < secondBefore);
            float afterShare = second.getHealth();
            second.invulnerableTime = 0;
            assertFalse(first.hurt(level.damageSources().generic(), 2));
            assertEquals(afterShare, second.getHealth());
         } finally {
            first.discard();
            second.discard();
         }
      });
   }

   @Test
   void fairyBoxKeepsFairyDataAcrossItemSerialization(Game game) {
      game.onServer(server -> {
         var level = server.overworld();
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(fairy);
         fairy.setOwnerUUID(UUID.randomUUID());
         fairy.setTame(true, false);
         fairy.setBehaviour(FairyState.BEHAVIOUR_WANDER);
         fairy.getFairyState().setWanderRadius(17);
         fairy.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));

         var box = new ItemStack(FairySpellbook.FAIRY_BOX.get());
         assertTrue(FairyBoxData.storeFairy(box, fairy, level.getGameTime()));
         var restored = ItemStack.parse(server.registryAccess(), box.save(server.registryAccess())).orElseThrow();
         var entry = FairyBoxData.snapshot(restored).getFirst();
         var recovered = FairyBoxData.createFairy(entry, level);
         assertNotNull(recovered);
         assertEquals(fairy.getUUID(), recovered.getUUID());
         assertEquals(17, recovered.getFairyState().getWanderRadius());
         assertTrue(recovered.getItemBySlot(EquipmentSlot.HEAD).is(Items.LEATHER_HELMET));
         return true;
      });
   }

   private static ResourceLocation id(String name) {
      return ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, name);
   }
}
