package cn.blockforge.generated.fairyspellbook.stagewright;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.effect.FairyIceTomb;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.event.FairyBehaviour;
import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongManager;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.EntityFairy;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.TargetEntityCastData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.ice_tomb.IceTombEntity;
import io.redspace.ironsspellbooks.entity.spells.blood_needle.BloodNeedle;
import io.redspace.ironsspellbooks.entity.spells.snowball.FrostField;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.List;
import java.util.UUID;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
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
         var replacement = EntityType.IRON_GOLEM.create(level);
         assertNotNull(replacement);
         replacement.setPos(Vec3.atBottomCenterOf(plot.at(8, 5, 6)));
         assertTrue(level.addFreshEntity(replacement));
         try {
            var state = cirno.getFairyState();
            var spell = SpellRegistry.ICICLE_SPELL.get();
            var data = new SpellData(spell, 1);
            var scroll = new ItemStack(ItemRegistry.SCROLL.get());
            ISpellContainer.createScrollContainer(spell, 1, scroll);
            state.setSpell(0, scroll);
            state.setSlotMode(0, FairyState.MODE_RANGED);
            assertTrue(cirno.respondToAttack(target));

            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(cirno, state, 0, data, target, false));
            cirno.setTarget(replacement);
            assertSame(replacement, cirno.getTarget());
            assertTrue(target.isAlive());
            int remaining = state.getMultiCast().getRemainingSegments();
            long now = level.getGameTime();
            for (int i = remaining; i > 0; i--) {
               var session = state.getMultiCast();
               assertNotNull(session);
               assertEquals(i, session.getRemainingSegments());
               session.setNextSegmentAt(now);
               FairySpellCaster.tickMultiCast(cirno, state, level);
               if (state.isMultiCasting()) assertEquals(replacement.getUUID(), state.getMultiCast().getTargetUuid());
            }
            assertFalse(state.isMultiCasting());
            assertTrue(state.getSpellReadyAt(0) > now);

            cirno.setTarget(target);
            state.setSpellCooldown(0, 0, 0);
            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(cirno, state, 0, data, target, false));
            FairySpellCaster.interruptMultiCast(cirno, state, now);
            assertFalse(state.isMultiCasting());
            assertTrue(state.getSpellReadyAt(0) > now);
         } finally {
            cirno.discard();
            target.discard();
            replacement.discard();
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
   void perfectFreezeAllowsAttacksThroughItsIceTomb(Game game, @Plot.Size(48) Plot plot) {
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
            target.invulnerableTime = 0;
            float frozenHealth = target.getHealth();
            assertTrue(tomb.hurt(level.damageSources().mobAttack(caster), 10));
            assertTrue(target.getHealth() < frozenHealth);
            assertFalse(tomb.isRemoved());
            assertSame(tomb, target.getVehicle());

            target.invulnerableTime = 0;
            frozenHealth = target.getHealth();
            assertTrue(target.hurt(level.damageSources().mobAttack(caster), 5));
            assertTrue(target.getHealth() < frozenHealth);
            assertSame(tomb, target.getVehicle());
            tomb.discard();
         } finally {
            target.discard();
            caster.discard();
         }
      });
   }

   @Test
   void lunaUsesFixedLoadoutAndEldritchBlastReleasesEveryElevenTicks(Game game, @Plot.Size(24) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var luna = FairySpellbook.LUNA.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(luna);
         assertNotNull(target);
         luna.setPos(Vec3.atBottomCenterOf(plot.at(6, 5, 6)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(11, 5, 6)));
         assertTrue(level.addFreshEntity(luna));
         assertTrue(level.addFreshEntity(target));
         try {
            var state = luna.getFairyState();
            assertEquals(120.0F, luna.getMaxHealth());
            assertEquals(120.0F, luna.getHealth());
            assertEquals(20, luna.getArmorValue());
            assertFalse(state.isAutoAttackEnabled());
            assertNull(luna.getTarget());
            assertEquals(5, luna.getSpellCastIntervalTicks());
            assertEquals(17, state.getSpellSlotCount());
            assertEquals(14, state.getCombatSlotCount());
            assertEquals(FairyState.MODE_MELEE, state.getSlotMode(7));
            assertEquals(FairyState.MODE_SELF_BUFF, state.getSlotMode(10));
            assertEquals(FairyState.MODE_SELF_HEAL, state.getSlotMode(14));
            assertEquals(FairyState.MODE_HEAL, state.getSlotMode(15));

            for (int slot : new int[]{0, 2, 3, 4, 6, 10, 11, 12, 13, 14, 15, 16}) {
               var data = FairySpellCaster.readScroll(state.getSpell(slot));
               assertNotNull(data, "Missing Iron's spell in slot " + slot);
               assertEquals(data.getSpell().getMaxLevel(), data.getLevel());
            }

            var optional = List.of("peyroscythe:black_fireball",
               "apprenticecodex:moon_light", "apprenticecodex:shiden", "apprenticecodex:slash_blade");
            int[] optionalSlots = {5, 7, 8, 9};
            for (int i = 0; i < optionalSlots.length; i++) {
               int slot = optionalSlots[i];
               var registered = SpellRegistry.getSpell(ResourceLocation.parse(optional.get(i)));
               var assigned = FairySpellCaster.readScroll(state.getSpell(slot));
               if (registered == null || registered == SpellRegistry.none()) {
                  assertNull(assigned, optional.get(i));
               } else {
                  assertNotNull(assigned, optional.get(i));
                  assertSame(registered, assigned.getSpell());
                  assertEquals(registered.getMaxLevel(), assigned.getLevel());
               }
            }

            assertEquals("irons_spellbooks:magic_arrow", FairySpellCaster.readScroll(state.getSpell(0)).getSpell().getSpellId());
            assertEquals("irons_spellbooks:lightning_bolt", FairySpellCaster.readScroll(state.getSpell(4)).getSpell().getSpellId());
            assertEquals("irons_spellbooks:counterspell", FairySpellCaster.readScroll(state.getSpell(6)).getSpell().getSpellId());
            assertEquals(FairyState.MODE_RANGED, state.getSlotMode(6));
            var data = FairySpellCaster.readScroll(state.getSpell(1));
            assertNotNull(data);
            assertSame(SpellRegistry.ELDRITCH_BLAST_SPELL.get(), data.getSpell());
            assertEquals(1, data.getLevel());
            var ordinary = FairySpellbook.TAMABLE_FAIRY.get().create(level);
            assertNotNull(ordinary);
            assertEquals(Math.round(FairySpellCaster.cooldownTicks(ordinary, data) * 0.25),
               FairySpellCaster.cooldownTicks(luna, data));
            ordinary.discard();

            assertTrue(luna.respondToAttack(target));
            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(luna, state, 1, data, target, false));
            var session = state.getMultiCast();
            long now = level.getGameTime();
            assertEquals(now + 11, session.getNextSegmentAt());
            assertEquals(11, session.getSegmentIntervalTicks());
            FairySpellCaster.tickMultiCast(luna, state, level);
            assertSame(session, state.getMultiCast());
            session.setNextSegmentAt(now);
            FairySpellCaster.tickMultiCast(luna, state, level);
            assertEquals(now + 11, state.getMultiCast().getNextSegmentAt());

            FairySpellCaster.interruptMultiCast(luna, state, now);
            assertEquals(now + 5, state.getNextCastAt());
            luna.setHealth(1);
            var heal = FairySpellCaster.readScroll(state.getSpell(14));
            assertEquals(FairySpellCaster.CastOutcome.MULTI_STARTED,
               FairySpellCaster.cast(luna, state, 14, heal, luna, false));
            assertFalse(state.isContinuousCasting());
            assertTrue(luna.getHealth() > 1);
            int extraCasts = state.getMultiCast().getRemainingSegments();
            assertTrue(extraCasts == 1 || extraCasts == 2);
            for (int remaining = extraCasts; remaining > 0; remaining--) {
               var healSession = state.getMultiCast();
               assertEquals(remaining, healSession.getRemainingSegments());
               assertEquals(5, healSession.getSegmentIntervalTicks());
               assertEquals(now + 5, healSession.getNextSegmentAt());
               FairySpellCaster.tickMultiCast(luna, state, level);
               assertSame(healSession, state.getMultiCast());

               float health = luna.getHealth();
               healSession.setNextSegmentAt(now);
               FairySpellCaster.tickMultiCast(luna, state, level);
               assertTrue(luna.getHealth() > health);
            }
            assertFalse(state.isMultiCasting());
            assertTrue(state.getSpellReadyAt(14) > now);
         } finally {
            luna.discard();
            target.discard();
         }
      });
   }

   @Test
   void lunaOwnerCanCycleBehaviour(Game game, @Bot.Name("LunaOwner") Bot bot, @Bot.Name("LunaVisitor") Bot visitor) {
      UUID id = bot.onServer(player -> {
         var luna = FairySpellbook.LUNA.get().create(player.serverLevel());
         assertNotNull(luna);
         luna.setPos(player.position());
         assertTrue(player.serverLevel().addFreshEntity(luna));
         var held = player.getMainHandItem();
         double chance = FairyConfig.TAME_CHANCE.get();
         try {
            FairyConfig.TAME_CHANCE.set(1.0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.ARCANE_CANDY.get()));
            assertTrue(luna.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction());
            assertTrue(luna.isTame());
            assertEquals(player.getUUID(), luna.getOwnerUUID());
            assertEquals(90, luna.getCurtsyTicksLeft());
            return luna.getUUID();
         } finally {
            FairyConfig.TAME_CHANCE.set(chance);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
         }
      });
      try {
         game.ticks(95);
         game.runOnServer(server -> {
            var owner = server.getPlayerList().getPlayerByName(bot.name());
            var other = server.getPlayerList().getPlayerByName(visitor.name());
            assertNotNull(owner);
            assertNotNull(other);
            var luna = assertInstanceOf(cn.blockforge.generated.fairyspellbook.entity.LunaEntity.class, owner.serverLevel().getEntity(id));
            var held = owner.getMainHandItem();
            boolean wasCrouching = owner.isShiftKeyDown();
            boolean visitorCrouching = other.isShiftKeyDown();
            try {
               assertFalse(luna.isCurtsying());
               assertEquals(FairyState.BEHAVIOUR_FOLLOW, luna.getBehaviour());
               other.setShiftKeyDown(true);
               luna.mobInteract(other, InteractionHand.MAIN_HAND);
               assertEquals(FairyState.BEHAVIOUR_FOLLOW, luna.getBehaviour());

               owner.setShiftKeyDown(true);
               owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
               for (int expected : new int[]{FairyState.BEHAVIOUR_SIT, FairyState.BEHAVIOUR_WANDER, FairyState.BEHAVIOUR_FOLLOW}) {
                  assertTrue(luna.mobInteract(owner, InteractionHand.MAIN_HAND).consumesAction());
                  assertEquals(expected, luna.getBehaviour());
               }
               owner.setShiftKeyDown(false);
               owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.FAIRY_DISMISS_BOOK.get()));
               luna.mobInteract(owner, InteractionHand.MAIN_HAND);
               assertTrue(luna.isTame());
               assertSame(owner.inventoryMenu, owner.containerMenu);
            } finally {
               owner.setShiftKeyDown(wasCrouching);
               other.setShiftKeyDown(visitorCrouching);
               owner.setItemInHand(InteractionHand.MAIN_HAND, held);
            }
         });
      } finally {
         bot.runOnServer(player -> {
            var luna = player.serverLevel().getEntity(id);
            if (luna != null) luna.discard();
         });
      }
   }

   @Test
   void summonedCirnoFrostFieldAndFreezeDamageSpareOwner(@Bot.Name("CirnoOwner") Bot bot) {
      bot.runOnServer(player -> {
         var world = player.serverLevel();
         var cirno = FairySpellbook.SUMMONED_CIRNO.get().create(world);
         var enemy = EntityType.ZOMBIE.create(world);
         assertNotNull(cirno);
         assertNotNull(enemy);
         cirno.setOwnerUUID(player.getUUID());
         cirno.setTame(true, false);
         var field = new FrostField(world);
         field.setOwner(cirno);
         try {
            assertTrue(DamageSources.isFriendlyFireBetween(cirno, player));
            assertTrue(DamageSources.isFriendlyFireBetween(player, cirno));
            int before = player.getTicksFrozen();
            field.applyEffect(player);
            assertEquals(before, player.getTicksFrozen());
            field.applyEffect(enemy);
            assertTrue(enemy.getTicksFrozen() > 0);

            var spell = SpellRegistry.getSpell(ResourceLocation.parse("irons_spellbooks:ray_of_frost"));
            var source = spell.getDamageSource(field, cirno).setFreezeTicks(50);
            float health = player.getHealth();
            assertFalse(DamageSources.applyDamage(player, 5, source));
            assertEquals(health, player.getHealth());
            assertEquals(before, player.getTicksFrozen());
         } finally {
            field.discard();
            cirno.discard();
            enemy.discard();
         }
      });
   }

   @Test
   void specialFairyTamingUsesTheContractMessage(@Bot.Name("ContractOwner") Bot bot) {
      bot.clearMessages();
      bot.runOnServer(player -> {
         var level = player.serverLevel();
         var held = player.getMainHandItem();
         double chance = FairyConfig.TAME_CHANCE.get();
         try {
            FairyConfig.TAME_CHANCE.set(1.0);
            for (var type : List.of(FairySpellbook.LUNA.get(), FairySpellbook.YORU.get())) {
               var fairy = type.create(level);
               assertNotNull(fairy);
               fairy.setPos(player.position());
               assertTrue(level.addFreshEntity(fairy));
               try {
                  player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.ARCANE_CANDY.get()));
                  assertTrue(fairy.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction());
                  assertEquals(player.getUUID(), fairy.getOwnerUUID());
               } finally {
                  fairy.discard();
               }
            }
         } finally {
            FairyConfig.TAME_CHANCE.set(chance);
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
         }
      });
      var messages = bot.messages().stream()
         .filter(message -> message.key().filter("message.fairy_spellbook.special_fairy_contract"::equals).isPresent())
         .toList();
      assertEquals(2, messages.size());
      for (int n = 0; n < messages.size(); n++) {
         var contents = assertInstanceOf(TranslatableContents.class, messages.get(n).text().getContents());
         var name = assertInstanceOf(Component.class, contents.getArgs()[0]);
         assertEquals(n == 0 ? "entity.fairy_spellbook.luna" : "entity.fairy_spellbook.yoru",
            assertInstanceOf(TranslatableContents.class, name.getContents()).getKey());
      }
      assertFalse(bot.messages().stream().anyMatch(message ->
         message.key().filter("message.fairy_spellbook.tamed"::equals).isPresent()));
   }

   @Test
   void yoruRegeneratesAtNightAndPersistsHerRevivalCooldown(Game game, @Plot.Size(24) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var yoru = FairySpellbook.YORU.get().create(level);
         assertNotNull(yoru);
         yoru.setPos(Vec3.atBottomCenterOf(plot.at(6, 5, 6)));
         long previousTime = level.getDayTime();
         try {
            assertEquals(120.0F, yoru.getHealth());
            assertEquals(20, yoru.getArmorValue());
            assertEquals(1.5, yoru.getAttributeValue(AttributeRegistry.BLOOD_SPELL_POWER));
            assertEquals(1.5, yoru.getAttributeValue(AttributeRegistry.BLOOD_MAGIC_RESIST));
            assertEquals(0.25, yoru.getSpellCooldownMultiplier());
            assertFalse(yoru.getFairyState().isAutoAttackEnabled());

            level.setDayTime(12_999);
            FairyBehaviour.onCastFinished(yoru, yoru.getFairyState(), level.getGameTime(), false);
            assertEquals(level.getGameTime() + 15, yoru.getFairyState().getNextCastAt());
            yoru.getFairyState().setNextCastAt(Long.MAX_VALUE);
            yoru.setHealth(40);
            yoru.tickCount = 20;
            yoru.tick();
            assertEquals(42.0F, yoru.getHealth());
            double dayPower = yoru.getAttributeValue(AttributeRegistry.SPELL_POWER);

            for (int time : new int[]{13_000, 23_000}) {
               level.setDayTime(time);
               FairyBehaviour.onCastFinished(yoru, yoru.getFairyState(), level.getGameTime(), false);
               assertEquals(level.getGameTime() + 5, yoru.getFairyState().getNextCastAt());
               yoru.getFairyState().setNextCastAt(Long.MAX_VALUE);
               yoru.setHealth(40);
               yoru.tickCount = 20;
               yoru.tick();
               assertEquals(50.0F, yoru.getHealth());
               assertEquals(dayPower * 2, yoru.getAttributeValue(AttributeRegistry.SPELL_POWER), 0.001);
            }

            level.setDayTime(23_001);
            assertEquals(15, yoru.getSpellCastIntervalTicks());
            yoru.tickCount = 20;
            yoru.tick();
            assertEquals(52.0F, yoru.getHealth());
            assertEquals(dayPower, yoru.getAttributeValue(AttributeRegistry.SPELL_POWER), 0.001);

            var holyVictim = FairySpellbook.YORU.get().create(level);
            var caster = EntityType.IRON_GOLEM.create(level);
            assertNotNull(holyVictim);
            assertNotNull(caster);
            try {
               holyVictim.setPos(yoru.position());
               var holy = SpellRegistry.DIVINE_SMITE_SPELL.get().getDamageSource(caster);
               assertTrue(DamageSources.applyDamage(holyVictim, 1000, holy));
               assertTrue(holyVictim.isDeadOrDying());
               var holySave = new CompoundTag();
               holyVictim.saveWithoutId(holySave);
               assertEquals(0, holySave.getLong("YoruReviveReadyAt"));
               assertFalse(holySave.contains("YoruRevivalOutlineEnd"));
            } finally {
               holyVictim.discard();
               caster.discard();
            }

            var damage = level.damageSources().genericKill();
            assertTrue(yoru.hurt(damage, 1000));
            assertTrue(yoru.isAlive());
            assertEquals(60.0F, yoru.getHealth());
            var saved = new CompoundTag();
            yoru.saveWithoutId(saved);
            assertEquals(level.getGameTime() + 12_000, saved.getLong("YoruReviveReadyAt"));
            assertEquals(level.getGameTime() + 200, saved.getLong("YoruRevivalOutlineEnd"));
            assertEquals(0xFF0000, yoru.getTeamColor());
            var restored = FairySpellbook.YORU.get().create(level);
            assertNotNull(restored);
            try {
               restored.load(saved);
               assertEquals(0xFF0000, restored.getTeamColor());
               restored.invulnerableTime = 0;
               restored.hurt(damage, 1000);
               assertTrue(restored.isDeadOrDying());
            } finally {
               restored.discard();
            }

            saved.putLong("YoruReviveReadyAt", level.getGameTime());
            yoru.load(saved);
            level.setDayTime(13000);
            yoru.invulnerableTime = 0;
            assertTrue(yoru.hurt(damage, 1000));
            assertTrue(yoru.isAlive());
            assertEquals(120.0F, yoru.getHealth());
         } finally {
            level.setDayTime(previousTime);
            yoru.discard();
         }
      });
   }

   @Test
   void yoruUsesFixedSpellsAndBloodStepTriggersAcupuncture(Game game, @Plot.Size(32) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var yoru = FairySpellbook.YORU.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(yoru);
         assertNotNull(target);
         yoru.setPos(Vec3.atBottomCenterOf(plot.at(12, 5, 12)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(16, 5, 12)));
         assertTrue(level.addFreshEntity(yoru));
         assertTrue(level.addFreshEntity(target));
         var area = yoru.getBoundingBox().inflate(24);
         try {
            var state = yoru.getFairyState();
            assertEquals(15, state.getSpellSlotCount());
            assertEquals(13, state.getCombatSlotCount());
            String[] ids = {
               "irons_spellbooks:blood_step", "irons_spellbooks:blood_slash", "irons_spellbooks:acupuncture",
               "irons_spellbooks:blood_needles", "apprenticecodex:bloody_arrow", "elder_tales:penetrating_blood",
               "irons_spellbooks:fire_arrow",
               "discerning_the_eldritch:libras_judgement", "discerning_the_eldritch:soul_set_ablaze",
               "discerning_the_eldritch:vein_ripper",
               "irons_spellbooks:heat_surge", "irons_spellbooks:abyssal_shroud",
               "irons_spellbooks:heartstop", "irons_spellbooks:heal", "irons_spellbooks:blessing_of_life"
            };
            for (int slot = 0; slot < ids.length; slot++) {
               var registered = SpellRegistry.getSpell(ResourceLocation.parse(ids[slot]));
               var data = FairySpellCaster.readScroll(state.getSpell(slot));
               if (registered == null || registered == SpellRegistry.none()) {
                  assertNull(data, ids[slot]);
               } else {
                  assertNotNull(data, ids[slot]);
                  assertEquals(ids[slot], data.getSpell().getSpellId());
                  assertEquals(registered.getMaxLevel(), data.getLevel());
               }
            }
            assertEquals(FairyState.MODE_RANGED, state.getSlotMode(7));
            assertEquals(FairyState.MODE_MELEE, state.getSlotMode(10));
            assertEquals(FairyState.MODE_SELF_BUFF, state.getSlotMode(11));
            var rangedPool = List.of(FairyConfig.FEAST_POOL_RANGED.getDefault().split(","));
            assertTrue(rangedPool.contains("discerning_the_eldritch:zealous_harbinger"));
            assertFalse(rangedPool.contains("discerning_the_eldritch:zealous_executioner"));
            assertEquals(FairyState.MODE_SELF_HEAL, state.getSlotMode(13));
            assertEquals(FairyState.MODE_HEAL, state.getSlotMode(14));
            assertTrue(yoru.skipsSpellChant(true, FairyState.MODE_MELEE));
            assertTrue(yoru.skipsSpellChant(false, FairyState.MODE_HEAL));
            assertTrue(yoru.skipsSpellChant(false, FairyState.MODE_SELF_HEAL));
            long dayTime = level.getDayTime();
            try {
               for (int i : new int[]{1, 3}) {
                  level.setDayTime(12999);
                  assertArrayEquals(new int[]{1, 1, 5}, yoru.getCustomMultiCastConfig(ids[i], 1));
                  level.setDayTime(13000);
                  assertArrayEquals(new int[]{2, 3, 5}, yoru.getCustomMultiCastConfig(ids[i], 1));
               }
            } finally {
               level.setDayTime(dayTime);
            }
            assertArrayEquals(new int[]{1, 2, 5}, yoru.getCustomMultiCastConfig(ids[0], 1));

            assertTrue(yoru.respondToAttack(target));
            var bloodStep = FairySpellCaster.readScroll(state.getSpell(0));
            var outcome = FairySpellCaster.cast(yoru, state, 0, bloodStep, target, false);
            assertTrue(outcome == FairySpellCaster.CastOutcome.COMPLETED || outcome == FairySpellCaster.CastOutcome.MULTI_STARTED);
            var needles = level.getEntitiesOfClass(BloodNeedle.class, area, needle -> needle.getOwner() == yoru);
            assertFalse(needles.isEmpty(), "Blood Step should produce Acupuncture's needles");
            if (state.isMultiCasting()) {
               var session = state.getMultiCast();
               assertEquals(1, session.getRemainingSegments());
               assertEquals(level.getGameTime() + 5, session.getNextSegmentAt());
               session.setNextSegmentAt(level.getGameTime());
               FairySpellCaster.tickMultiCast(yoru, state, level);
               assertFalse(state.isMultiCasting());
               assertTrue(level.getEntitiesOfClass(BloodNeedle.class, area, needle -> needle.getOwner() == yoru).size() > needles.size());
            }
         } finally {
            level.getEntitiesOfClass(BloodNeedle.class, area, needle -> needle.getOwner() == yoru).forEach(needle -> needle.discard());
            target.discard();
            yoru.discard();
         }
      });
   }

   @Test
   void yoruDrainsHealthOnlyFromBloodSpellDamage(Game game, @Plot.Size(16) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var yoru = FairySpellbook.YORU.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(yoru);
         assertNotNull(target);
         yoru.setPos(Vec3.atBottomCenterOf(plot.at(6, 5, 6)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(8, 5, 6)));
         assertTrue(level.addFreshEntity(yoru));
         assertTrue(level.addFreshEntity(target));
         try {
            yoru.setHealth(30);
            float health = target.getHealth();
            var needles = SpellRegistry.BLOOD_NEEDLES_SPELL.get().getDamageSource(yoru);
            assertTrue(target.hurt(needles, 12));
            assertEquals(30 + (health - target.getHealth()) * (0.25F + needles.getLifestealPercent()), yoru.getHealth(), 0.001F);

            yoru.setHealth(30);
            target.invulnerableTime = 0;
            health = target.getHealth();
            var slash = SpellRegistry.BLOOD_SLASH_SPELL.get().getDamageSource(yoru);
            assertTrue(target.hurt(slash, 12));
            assertEquals(30 + (health - target.getHealth()) * (0.25F + slash.getLifestealPercent()), yoru.getHealth(), 0.001F);
            float healed = yoru.getHealth();
            target.invulnerableTime = 0;
            assertTrue(target.hurt(SpellRegistry.FIRE_ARROW_SPELL.get().getDamageSource(yoru), 8));
            assertEquals(healed, yoru.getHealth());
         } finally {
            target.discard();
            yoru.discard();
         }
      });
   }

   @Test
   void fairyBlessingNotifiesRecipient(@Bot.Name("BlessingRecipient") Bot bot) {
      bot.clearMessages();
      bot.runOnServer(player -> {
         var level = player.serverLevel();
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(fairy);
         fairy.setPos(player.position());
         fairy.setOwnerUUID(player.getUUID());
         fairy.setTame(true, false);
         var magic = new MagicData(true);
         magic.setAdditionalCastData(new TargetEntityCastData(player));
         try {
            FairySpellbook.FAIRY_BLESSING_SPELL.get().onCast(level, 1, fairy, CastSource.MOB, magic);
            assertTrue(player.hasEffect(FairySpellbook.FAIRY_BLESSING_EFFECT));
         } finally {
            player.removeEffect(FairySpellbook.FAIRY_BLESSING_EFFECT);
            fairy.discard();
         }
      });
      assertTrue(bot.messages().stream().anyMatch(message ->
         message.key().filter("ui.irons_spellbooks.spell_target_success_self"::equals).isPresent()));
   }

   @Test
   void frogIceDoesNotPassAttacksThrough(Game game, @Plot.Size(16) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var frog = EntityType.FROG.create(level);
         var attacker = EntityType.ZOMBIE.create(level);
         assertNotNull(frog);
         assertNotNull(attacker);
         frog.setPos(Vec3.atBottomCenterOf(plot.at(6, 4, 6)));
         assertTrue(level.addFreshEntity(frog));
         try {
            assertTrue(FairyIceTomb.freeze(level, frog, false));
            var tomb = assertInstanceOf(IceTombEntity.class, frog.getVehicle());
            assertFalse(tomb.hurt(level.damageSources().mobAttack(attacker), 5));
            assertEquals(frog.getMaxHealth(), frog.getHealth());
            assertSame(tomb, frog.getVehicle());
            tomb.discard();
         } finally {
            frog.discard();
         }
      });
   }

   @Test
   void automaticAttackSkipsWildFairies(Game game, @Plot.Size(32) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         var wildType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("touhou_little_maid:fairy"));
         var wild = assertInstanceOf(EntityFairy.class, wildType.create(level));
         var zombie = EntityType.ZOMBIE.create(level);
         assertNotNull(fairy);
         assertNotNull(zombie);
         assertTrue(FairyConfig.isAutoAttackBlacklisted(wildType));
         fairy.setPos(Vec3.atBottomCenterOf(plot.at(12, 5, 12)));
         wild.setPos(Vec3.atBottomCenterOf(plot.at(13, 5, 12)));
         zombie.setPos(Vec3.atBottomCenterOf(plot.at(16, 5, 12)));
         assertTrue(level.addFreshEntity(fairy));
         assertTrue(level.addFreshEntity(wild));
         assertTrue(level.addFreshEntity(zombie));
         try {
            fairy.tickCount = Math.floorMod(-fairy.getId(), 10);
            fairy.getFairyState().setAutoAttackEnabled(true);
            FairyBehaviour.tick(fairy, level);
            assertSame(zombie, fairy.getTarget());

            fairy.clearTarget();
            zombie.discard();
            FairyBehaviour.tick(fairy, level);
            assertNull(fairy.getTarget());
         } finally {
            fairy.discard();
            wild.discard();
            zombie.discard();
         }
      });
   }

   @Test
   void firstTameAndRetamePlayCurtsyAndPauseFairy(Game game, @Plot.Size(24) Plot plot, @Bot.Name("CurtsyOwner") Bot bot) {
      bot.moveTo(plot.dimension(), plot.at(10, 4, 10));
      Vec3 origin = Vec3.atBottomCenterOf(plot.at(10, 4, 7));
      UUID fairyId = bot.onServer(player -> {
         var level = player.serverLevel();
         var wildType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("touhou_little_maid:fairy"));
         var wild = assertInstanceOf(EntityFairy.class, wildType.create(level));
         wild.setPos(origin);
         var fairy = TamableFairyEntity.convertFromWild(wild, player, level);
         assertNotNull(fairy);
         assertEquals(90, fairy.getCurtsyTicksLeft());
         assertFalse(fairy.isEffectiveAi());
         assertEquals(0.0F, fairy.getYRot(), 1.0F);
         fairy.move(MoverType.SELF, new Vec3(1, 0, 0));
         assertEquals(origin, fairy.position());
         fairy.setDeltaMovement(0.3, 0.5, 0.3);
         return fairy.getUUID();
      });
      try {
         game.ticks(40);
         bot.runOnServer(player -> {
            var fairy = assertInstanceOf(TamableFairyEntity.class, player.serverLevel().getEntity(fairyId));
            assertTrue(fairy.isCurtsying());
            assertEquals(origin, fairy.position());
            assertFalse(FairyLivingSongManager.findSingers(player.serverLevel(), player).contains(fairy));
         });
         game.ticks(55);
         bot.runOnServer(player -> {
            var fairy = assertInstanceOf(TamableFairyEntity.class, player.serverLevel().getEntity(fairyId));
            assertFalse(fairy.isCurtsying());
            assertTrue(fairy.isEffectiveAi());
            fairy.dismissFairy();
            var held = player.getMainHandItem();
            double chance = FairyConfig.TAME_CHANCE.get();
            try {
               FairyConfig.TAME_CHANCE.set(1.0);
               player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(FairySpellbook.ARCANE_CANDY.get()));
               assertTrue(fairy.mobInteract(player, InteractionHand.MAIN_HAND).consumesAction());
               assertEquals(player.getUUID(), fairy.getOwnerUUID());
               assertEquals(90, fairy.getCurtsyTicksLeft());
               assertFalse(fairy.isEffectiveAi());
            } finally {
               FairyConfig.TAME_CHANCE.set(chance);
               player.setItemInHand(InteractionHand.MAIN_HAND, held);
            }
         });
      } finally {
         game.runOnServer(server -> {
            var level = server.getLevel(plot.dimension());
            if (level != null && level.getEntity(fairyId) instanceof TamableFairyEntity fairy) {
               fairy.discard();
            }
         });
      }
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
