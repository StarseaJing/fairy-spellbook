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
import io.redspace.ironsspellbooks.data.MagicData;
import io.redspace.ironsspellbooks.registries.AttributeRegistry;
import io.redspace.ironsspellbooks.registries.ComponentRegistry;
import io.redspace.ironsspellbooks.registries.SpellRegistry;
import io.redspace.skillcasting.cast.CastSource;
import cn.blockforge.generated.fairyspellbook.spell.FairyScrolls;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellData;
import io.redspace.ironsspellbooks.spells.SpellCastSources;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.EntityCasterRef;
import io.redspace.skillcasting.cast.SkillcastingData;
import io.redspace.skillcasting.cast.SkillcastingManager;
import io.redspace.skillcasting.registry.SkillcastingComponentTypes;
import io.redspace.skillcasting.relation.Allyship;
import io.redspace.skillcasting.summon.SummonHelper;
import io.redspace.skillcasting.summon.SummonManager;
import net.minecraft.server.level.ServerPlayer;
import io.redspace.skillcasting.component.TargetedEntitiesData;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.entity.spells.fireball.SmallMagicFireball;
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
import net.minecraft.nbt.ListTag;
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
   private static CastContext context(net.minecraft.world.entity.LivingEntity caster, AbstractSpell spell, int rank) {
      return SkillcastingManager.buildCastContext(new EntityCasterRef(caster), spell.holder(), rank, CastSource.EMPTY);
   }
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
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var cirno = FairySpellbook.CIRNO.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         assertNotNull(cirno);
         assertNotNull(target);
         var replacement = EntityType.IRON_GOLEM.create(level);
         assertNotNull(replacement);
         cirno.setPos(Vec3.atBottomCenterOf(plot.at(4, 5, 4)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(8, 5, 4)));
         assertTrue(level.addFreshEntity(cirno));
         assertTrue(level.addFreshEntity(target));
         replacement.setPos(Vec3.atBottomCenterOf(plot.at(8, 5, 6)));
         assertTrue(level.addFreshEntity(replacement));
         try {
            var state = cirno.getFairyState();
            var spell = SpellRegistry.ICICLE_SPELL.get();
            var data = new FairySpellData(spell, 1);
            var scroll = new ItemStack(ItemRegistry.SCROLL.get());
            FairyScrolls.set(spell, 1, scroll);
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
               if (state.isMultiCasting()) { assertEquals(replacement.getUUID(), state.getMultiCast().getTargetUuid()); }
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
   void blazeStormFollowsMovingAndReplacementTargets(Game game, @Plot.Size(32) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         var target = EntityType.IRON_GOLEM.create(level);
         var replacement = EntityType.IRON_GOLEM.create(level);
         assertNotNull(fairy);
         assertNotNull(target);
         assertNotNull(replacement);
         fairy.setPos(Vec3.atBottomCenterOf(plot.at(8, 7, 14)));
         target.setPos(Vec3.atBottomCenterOf(plot.at(19, 6, 14)));
         replacement.setPos(Vec3.atBottomCenterOf(plot.at(8, 6, 23)));
         assertTrue(level.addFreshEntity(fairy));
         assertTrue(level.addFreshEntity(target));
         assertTrue(level.addFreshEntity(replacement));
         var state = fairy.getFairyState();

         try {
            var spell = SpellRegistry.BLAZE_STORM_SPELL.get();
            var data = new FairySpellData(spell, 1);
            var scroll = new ItemStack(ItemRegistry.SCROLL.get());
            FairyScrolls.set(spell, 1, scroll);
            state.setSpell(0, scroll);
            state.setSlotMode(0, FairyState.MODE_RANGED);
            assertTrue(fairy.respondToAttack(target));
            assertEquals(FairySpellCaster.CastOutcome.CONTINUOUS_STARTED,
               FairySpellCaster.cast(fairy, state, 0, data, target, false));

            target.setPos(Vec3.atBottomCenterOf(plot.at(19, 6, 5)));
            for (int i = 0; i < 21; i++) FairySpellCaster.tickContinuousCast(fairy, state, level);
            var newest = assertLatestBlazeStormShot(level, fairy, target, -1);
            assertNotNull(state.getCastContext());
            var aim = state.getCastContext().direction();
            var origin = state.getCastContext().position();
            assertTrue(target.getBoundingBox().clip(origin, origin.add(aim.scale(20))).isPresent());

            assertTrue(fairy.respondToAttack(replacement));
            target.discard();
            for (int i = 0; i < spell.continuousInterval(); i++) FairySpellCaster.tickContinuousCast(fairy, state, level);
            assertEquals(replacement.getUUID(), state.getContinuousCast().getTargetUuid());
            assertLatestBlazeStormShot(level, fairy, replacement, newest.getId());
         } finally {
            FairySpellCaster.interruptContinuousCast(fairy, state, level.getGameTime());
            for (var fireball : level.getEntitiesOfClass(SmallMagicFireball.class, fairy.getBoundingBox().inflate(3),
               projectile -> projectile.getOwner() == fairy)) {
               fireball.discard();
            }
            fairy.discard();
            target.discard();
            replacement.discard();
         }
      });
   }

   private static SmallMagicFireball assertLatestBlazeStormShot(net.minecraft.server.level.ServerLevel level,
      TamableFairyEntity fairy, net.minecraft.world.entity.LivingEntity target, int afterId) {
      var shot = level.getEntitiesOfClass(SmallMagicFireball.class, fairy.getBoundingBox().inflate(3),
         projectile -> projectile.getOwner() == fairy && projectile.getId() > afterId).stream()
         .max(java.util.Comparator.comparingInt(SmallMagicFireball::getId)).orElseThrow();
      var toTarget = target.getBoundingBox().getCenter().subtract(shot.position()).normalize();
      assertTrue(shot.getDeltaMovement().normalize().dot(toTarget) > 0.98, "Fireball should fly toward the current target");
      return shot;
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
         FairyScrolls.set(spell, 1, scroll);
         var held = player.getMainHandItem();
         try {
            player.setItemInHand(InteractionHand.MAIN_HAND, scroll);
            scroll.use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
            assertFalse(SkillcastingData.get(player).isCasting());
            assertSame(scroll, player.getMainHandItem());
            assertEquals(1, scroll.getCount());
            assertSame(spell, FairyScrolls.read(scroll).getSpell());
         } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND, held);
         }
      });
      assertTrue(bot.messages().stream()
         .anyMatch(message -> message.key().filter("message.fairy_spellbook.living_song_scroll_disabled"::equals).isPresent()));
   }

   @Test
   void livingSongStillStartsAndStopsFromSpellbook(Game game, @Bot.Name("SongBookCaster") Bot bot) {
      var spell = FairySpellbook.LIVING_SONG_SPELL.get();
      prepareSpellbookCaster(game, bot);
      var singer = bot.onServer(player -> {
         var level = player.serverLevel();
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(fairy);
         fairy.setPos(player.position());
         fairy.setOwnerUUID(player.getUUID());
         fairy.setTame(true, false);
         assertTrue(level.addFreshEntity(fairy));
         return fairy;
      });
      game.afterTest(server -> {
         var player = server.getPlayerList().getPlayerByName(bot.name());
         if (player != null) FairyLivingSongManager.stopSong(player);
         singer.discard();
      });
      bot.runOnServer(player -> beginSpellbookCast(player, spell, 1));
      game.ticks(65);
      bot.runOnServer(player -> {
         assertTrue(FairyLivingSongManager.hasSession(player.getUUID()));
         assertTrue(SkillcastingData.get(player).recasts().hasRecast(spell));
         beginSpellbookCast(player, spell, 1);
      });
      game.ticks(65);
      bot.runOnServer(player -> {
         assertFalse(FairyLivingSongManager.hasSession(player.getUUID()));
         assertFalse(SkillcastingData.get(player).recasts().hasRecast(spell));
      });
   }

   @Test
   void spellbookSummonsAndRecallsCirnoAndFeastFairies(Game game, @Bot.Name("SummonCaster") Bot bot) {
      prepareSpellbookCaster(game, bot);
      for (var spell : List.of(FairySpellbook.ICE_FAIRY_SPELL.get(), FairySpellbook.FAIRY_FEAST_SPELL.get())) {
         boolean iceFairy = spell == FairySpellbook.ICE_FAIRY_SPELL.get();
         bot.runOnServer(player -> beginSpellbookCast(player, spell, 2));
         game.ticks(65);
         bot.runOnServer(player -> {
            var summons = SummonHelper.getSummons(player.getServer(), new EntityCasterRef(player).id());
            assertFalse(summons.isEmpty());
            if (iceFairy) assertEquals(1, summons.size());
            for (var summon : summons) {
               var fairy = assertInstanceOf(TamableFairyEntity.class, summon);
               assertEquals(iceFairy ? 50f : 30f, fairy.getMaxHealth(), 0.001f);
               assertEquals(player.getUUID(), fairy.getOwnerUUID());
            }
            assertTrue(SkillcastingData.get(player).recasts().hasRecast(spell));
            beginSpellbookCast(player, spell, 2);
         });
         game.ticks(65);
         bot.runOnServer(player -> {
            assertTrue(SummonHelper.getSummons(player.getServer(), new EntityCasterRef(player).id()).isEmpty());
            assertFalse(SkillcastingData.get(player).recasts().hasRecast(spell));
         });
      }
   }

   @Test
   void summonSessionUsesSkillcastingCastResults(Game game, @Plot.Size(24) Plot plot) {
      game.runOnServer(server -> {
         var level = server.getLevel(plot.dimension());
         assertNotNull(level);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(level);
         assertNotNull(fairy);
         fairy.setPos(Vec3.atBottomCenterOf(plot.at(12, 6, 12)));
         assertTrue(level.addFreshEntity(fairy));

         var spell = SpellRegistry.SUMMON_VEX_SPELL.get();
         var data = new FairySpellData(spell, 1);
         var scroll = new ItemStack(ItemRegistry.SCROLL.get());
         FairyScrolls.set(spell, 1, scroll);
         var state = fairy.getFairyState();
         state.setSpell(0, scroll);
         state.setSlotMode(0, FairyState.MODE_RANGED);
         long now = level.getGameTime();
         try {
            assertEquals(FairySpellCaster.CastOutcome.CONTINUOUS_STARTED,
               FairySpellCaster.cast(fairy, state, 0, data, null, false));
            int ticks = state.getContinuousCast().getRemainingCastTicks();
            for (int i = 0; i < ticks; i++) FairySpellCaster.tickContinuousCast(fairy, state, level);

            assertFalse(state.isMultiCasting());
            var session = state.getSummonSession();
            assertNotNull(session);
            var summons = SummonHelper.getSummons(server, new EntityCasterRef(fairy).id());
            assertFalse(summons.isEmpty());
            assertEquals(java.util.Set.copyOf(summons.stream().map(net.minecraft.world.entity.Entity::getUUID).toList()), session.getSummons());
            FairySpellCaster.tickSummonSession(fairy, state, level, now + 200);
            assertNull(state.getSummonSession());
            assertTrue(summons.stream().allMatch(net.minecraft.world.entity.Entity::isRemoved));
         } finally {
            FairySpellCaster.recallSummons(fairy, state, level, now);
            fairy.discard();
         }
      });
   }

   @Test
   void summonedFairiesUseSkillcastingLifetime(Game game, @Bot.Name("SummonLifetime") Bot bot) {
      int summonId = bot.onServer(player -> {
         var level = player.serverLevel();
         var summon = FairySpellbook.SUMMONED_CIRNO.get().create(level);
         assertNotNull(summon);
         summon.setPos(player.position().add(2, 1, 0));
         summon.setNoGravity(true);
         summon.setOwnerUUID(player.getUUID());
         summon.setTame(true, false);
         var spell = FairySpellbook.ICE_FAIRY_SPELL.get();
         var context = context(player, spell, 1);
         assertSame(summon, SummonManager.summon(context, summon, 30));
         return summon.getId();
      });
      game.ticks(5);
      bot.runOnServer(player -> {
         var summon = player.serverLevel().getEntity(summonId);
         assertNotNull(summon);
         assertTrue(SummonHelper.isSummon(summon));
         var tag = new CompoundTag();
         assertTrue(summon.save(tag));
         assertFalse(tag.contains("SummonedTicksLeft"));
      });
      game.ticks(32);
      bot.runOnServer(player -> assertNull(player.serverLevel().getEntity(summonId)));
   }

   private static void prepareSpellbookCaster(Game game, Bot bot) {
      var restore = bot.onServer(player -> {
         var maxMana = player.getAttribute(AttributeRegistry.MAX_MANA);
         assertNotNull(maxMana);
         var data = MagicData.get(player);
         double previousMax = maxMana.getBaseValue();
         float previousMana = data.getMana();
         maxMana.setBaseValue(1000);
         data.setMana(1000);
         return (Runnable) () -> {
            maxMana.setBaseValue(previousMax);
            data.setMana(previousMana);
         };
      });
      game.afterTest(server -> restore.run());
   }

   private static void beginSpellbookCast(ServerPlayer player, AbstractSpell spell, int rank) {
      var caster = new EntityCasterRef(player);
      var source = CastSource.of(SpellCastSources.SPELLBOOK, EquipmentSlot.MAINHAND);
      assertTrue(SkillcastingManager.attemptInitiateCast(caster, spell.holder(), rank, source));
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
            var spell = FairySpellbook.PERFECT_FREEZE_SPELL.get();
            spell.onCast(level, context(caster, spell, 2));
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
               if (registered == null) {
                  assertNull(assigned, optional.get(i));
               } else {
                  assertNotNull(assigned, optional.get(i));
                  assertSame(registered, assigned.getSpell());
                  assertEquals(registered.getMaxLevel(), assigned.getLevel());
               }
            }

            assertEquals("irons_spellbooks:magic_arrow", FairySpellCaster.readScroll(state.getSpell(0)).getSpell().getSkillId().toString());
            assertEquals("irons_spellbooks:lightning_bolt", FairySpellCaster.readScroll(state.getSpell(4)).getSpell().getSkillId().toString());
            assertEquals("irons_spellbooks:counterspell", FairySpellCaster.readScroll(state.getSpell(6)).getSpell().getSkillId().toString());
            assertEquals(FairyState.MODE_RANGED, state.getSlotMode(6));
            assertTrue(luna.respondToAttack(target));
            var data = FairySpellCaster.readScroll(state.getSpell(1));
            assertNotNull(data);
            assertSame(SpellRegistry.ELDRITCH_BLAST_SPELL.get(), data.getSpell());
            assertEquals(1, data.getLevel());
            var ordinary = FairySpellbook.TAMABLE_FAIRY.get().create(level);
            assertNotNull(ordinary);
            assertEquals(Math.round(FairySpellCaster.cooldownTicks(ordinary, data) * 0.25),
               FairySpellCaster.cooldownTicks(luna, data));
            ordinary.discard();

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
            assertTrue(Allyship.isFriendlyFireBetween(cirno, player));
            int before = player.getTicksFrozen();
            field.applyEffect(player);
            assertEquals(before, player.getTicksFrozen());
            field.applyEffect(enemy);
            assertTrue(enemy.getTicksFrozen() > 0);

            var spell = SpellRegistry.getSpell(ResourceLocation.parse("irons_spellbooks:ray_of_frost"));
            var source = spell.getDamageSource(player.level(), field, cirno).setFreezeTicks(50);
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
            var bloodSpell = SpellRegistry.BLOOD_SLASH_SPELL.get();
            var fireSpell = SpellRegistry.FIRE_ARROW_SPELL.get();
            float dayBlood = bloodSpell.getSpellPowerMultiplier(context(yoru, bloodSpell, 1));
            float dayFire = fireSpell.getSpellPowerMultiplier(context(yoru, fireSpell, 1));
            assertEquals(1.5, dayBlood / bloodSpell.getConfigPowerMultiplier(), 0.001);
            assertEquals(1.0, dayFire / fireSpell.getConfigPowerMultiplier(), 0.001);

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
               assertEquals(dayBlood * 2, bloodSpell.getSpellPowerMultiplier(context(yoru, bloodSpell, 1)), 0.001);
               assertEquals(dayFire * 2, fireSpell.getSpellPowerMultiplier(context(yoru, fireSpell, 1)), 0.001);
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
               var holy = SpellRegistry.DIVINE_SMITE_SPELL.get().getDamageSource(level, caster, caster);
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
               if (registered == null) {
                  assertNull(data, ids[slot]);
               } else {
                  assertNotNull(data, ids[slot]);
                  assertEquals(ids[slot], data.getSpell().getSkillId().toString());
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

            var bloodStep = FairySpellCaster.readScroll(state.getSpell(0));
            assertTrue(yoru.respondToAttack(target));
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
            var needles = SpellRegistry.BLOOD_NEEDLES_SPELL.get().getDamageSource(level, yoru, yoru);
            assertTrue(target.hurt(needles, 12));
            assertEquals(30 + (health - target.getHealth()) * (0.25F + needles.getLifestealPercent()), yoru.getHealth(), 0.001F);

            yoru.setHealth(30);
            target.invulnerableTime = 0;
            health = target.getHealth();
            var slash = SpellRegistry.BLOOD_SLASH_SPELL.get().getDamageSource(level, yoru, yoru);
            assertTrue(target.hurt(slash, 12));
            assertEquals(30 + (health - target.getHealth()) * (0.25F + slash.getLifestealPercent()), yoru.getHealth(), 0.001F);
            float healed = yoru.getHealth();
            target.invulnerableTime = 0;
            assertTrue(target.hurt(SpellRegistry.FIRE_ARROW_SPELL.get().getDamageSource(level, yoru, yoru), 8));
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
         var spell = FairySpellbook.FAIRY_BLESSING_SPELL.get();
         var context = context(fairy, spell, 1);
         context.set(SkillcastingComponentTypes.TARGETED_ENTITIES, new TargetedEntitiesData(player));
         try {
            spell.onCast(level, context);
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
         BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("touhou_little_maid_spell:stellar_witch"))
            .ifPresent(type -> assertTrue(FairyConfig.isAutoAttackBlacklisted(type)));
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

            fairy.getFairyState().setAutoAttackEnabled(false);
            assertNull(fairy.resolveCombatTarget(level), "Passive fairy kept an automatically acquired target");
            assertFalse(fairy.trySetAutoAttackTarget(zombie), "Passive fairy acquired a bystander");
            fairy.setTarget(zombie);
            assertSame(zombie, fairy.getTarget(), "Passive fairy refused an external target");
            fairy.setTarget(null);
            assertSame(zombie, fairy.getTarget(), "External clear removed a valid target");
            assertTrue(fairy.respondToAttack(wild));
            assertSame(wild, fairy.getTarget());
            wild.discard();
            assertSame(zombie, fairy.resolveCombatTarget(level), "Fairy lost its first target after retaliation");
            fairy.getFairyState().setAutoAttackEnabled(true);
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
         var scroll = FairyScrolls.read(fairy.getFairyState().getSpell(5));
         assertNotNull(scroll);
         assertEquals(3, scroll.getLevel());
         assertEquals("irons_spellbooks:heal", scroll.getSpell().getSkillId().toString());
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
         var freeze = new FairySpellData(FairySpellbook.PERFECT_FREEZE_SPELL.get(), 1);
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
   void readsIron3ScrollsStoredInFairyState(Game game) {
      game.runOnServer(server -> {
         var level = server.overworld();

         // Iron's Spells 3.16.5 saved its scroll in this item component.
         var legacySlot = new CompoundTag();
         legacySlot.putString("id", "fairy_spellbook:perfect_freeze");
         legacySlot.putInt("index", 0);
         legacySlot.putInt("level", 2);
         var spellSlots = new ListTag();
         spellSlots.add(legacySlot);

         var legacyContainer = new CompoundTag();
         legacyContainer.putInt("maxSpells", 1);
         legacyContainer.putBoolean("mustEquip", false);
         legacyContainer.putBoolean("spellWheel", false);
         legacyContainer.put("data", spellSlots);
         var components = new CompoundTag();
         components.put("irons_spellbooks:spell_container", legacyContainer);
         var legacyScroll = new CompoundTag();
         legacyScroll.putString("id", "irons_spellbooks:scroll");
         legacyScroll.putInt("count", 1);
         legacyScroll.put("components", components);

         var spells = new ListTag();
         spells.add(legacyScroll);
         var savedFairy = new CompoundTag();
         savedFairy.put("Spells", spells);
         var state = new FairyState();
         state.loadFromTag(savedFairy, level.registryAccess());

         var stack = state.getSpell(0);
         assertTrue(stack.has(ComponentRegistry.SPELL_CONTAINER));
         var migrated = FairyScrolls.read(stack);
         assertNotNull(migrated);
         assertSame(FairySpellbook.PERFECT_FREEZE_SPELL.get(), migrated.getSpell());
         assertEquals(2, migrated.getLevel());
         assertTrue(stack.has(ComponentRegistry.SCROLL_CONTAINER));
         assertFalse(stack.has(ComponentRegistry.SPELL_CONTAINER));

         var reloaded = new FairyState();
         reloaded.loadFromTag(state.saveToTag(level.registryAccess()), level.registryAccess());
         assertEquals(migrated, FairyScrolls.read(reloaded.getSpell(0)));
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
