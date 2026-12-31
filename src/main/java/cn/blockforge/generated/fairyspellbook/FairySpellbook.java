package cn.blockforge.generated.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.compat.MaidAttributes;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.effect.FairyBlessingEffect;
import cn.blockforge.generated.fairyspellbook.effect.FairyLifeLinkEffect;
import cn.blockforge.generated.fairyspellbook.effect.FrostVulnerabilityEffect;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.LunaEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import cn.blockforge.generated.fairyspellbook.item.FairyDismissBookItem;
import cn.blockforge.generated.fairyspellbook.item.ArcaneCandyItem;
import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import cn.blockforge.generated.fairyspellbook.network.ModNetwork;
import cn.blockforge.generated.fairyspellbook.spell.FairyBlessingSpell;
import cn.blockforge.generated.fairyspellbook.spell.FairyFeastSpell;
import cn.blockforge.generated.fairyspellbook.spell.FairyLifeLinkSpell;
import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongSpell;
import cn.blockforge.generated.fairyspellbook.spell.IceFairySpell;
import cn.blockforge.generated.fairyspellbook.spell.PerfectFreezeSpell;
import com.mojang.logging.LogUtils;
import io.redspace.skillcasting.registry.SkillcastingRegistries;
import io.redspace.skillcasting.skill.AbstractSkill;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import cn.blockforge.generated.fairyspellbook.spell.FairyScrolls;
import java.util.Comparator;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig.Type;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.slf4j.Logger;

@Mod("fairy_spellbook")
public final class FairySpellbook {
   public static final String MOD_ID = "fairy_spellbook";
   public static final Logger LOGGER = LogUtils.getLogger();
   private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_SUMMON_VOICE = registerSound("entity.cirno.summon");
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_ATTACK_VOICE = registerSound("entity.cirno.spell_attack");
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_HURT_VOICE = registerSound("entity.cirno.hurt");
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_DEATH_VOICE = registerSound("entity.cirno.death");
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_KILL_VOICE = registerSound("entity.cirno.kill");
   public static final DeferredHolder<SoundEvent, SoundEvent> CIRNO_PERFECT_FREEZE_VOICE = registerSound("entity.cirno.perfect_freeze");
   public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, "fairy_spellbook");
   public static final DeferredHolder<EntityType<?>, EntityType<TamableFairyEntity>> TAMABLE_FAIRY = ENTITIES.register(
      "tamable_fairy", () -> Builder.of(TamableFairyEntity::new, MobCategory.CREATURE).sized(0.6F, 1.5F).clientTrackingRange(10).build("tamable_fairy")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<CirnoEntity>> CIRNO = ENTITIES.register(
      "cirno", () -> Builder.of(CirnoEntity::new, MobCategory.MONSTER).sized(0.6F, 1.5F).clientTrackingRange(10).build("cirno")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<LunaEntity>> LUNA = ENTITIES.register(
      "luna", () -> Builder.of(LunaEntity::new, MobCategory.CREATURE).sized(0.6F, 1.5F).clientTrackingRange(10).build("fairy_spellbook:luna")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<YoruEntity>> YORU = ENTITIES.register(
      "yoru", () -> Builder.of(YoruEntity::new, MobCategory.CREATURE).sized(0.6F, 1.5F).clientTrackingRange(10).build("fairy_spellbook:yoru")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SummonedFairyEntity>> SUMMONED_FAIRY = ENTITIES.register(
      "summoned_fairy", () -> Builder.of(SummonedFairyEntity::new, MobCategory.CREATURE).sized(0.6F, 1.5F).clientTrackingRange(10).build("summoned_fairy")
   );
   public static final DeferredHolder<EntityType<?>, EntityType<SummonedCirnoEntity>> SUMMONED_CIRNO = ENTITIES.register(
      "summoned_cirno", () -> Builder.of(SummonedCirnoEntity::new, MobCategory.MONSTER).sized(0.6F, 1.5F).clientTrackingRange(10).build("summoned_cirno")
   );
   public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, "fairy_spellbook");
   public static final DeferredHolder<MenuType<?>, MenuType<FairySpellMenu>> FAIRY_MENU = MENUS.register(
      "fairy_spell", () -> IMenuTypeExtension.create((windowId, inv, data) -> new FairySpellMenu(windowId, inv, data))
   );
   public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "fairy_spellbook");
   public static final DeferredHolder<Item, Item> FAIRY_BOX = ITEMS.register(
      "fairy_box", () -> new FairyBoxItem(new Item.Properties().stacksTo(1).rarity(Rarity.RARE))
   );
   public static final DeferredHolder<Item, Item> FAIRY_DISMISS_BOOK = ITEMS.register(
      "fairy_dismiss_book", () -> new FairyDismissBookItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))
   );
   public static final DeferredHolder<Item, Item> CIRNO_SPAWN_EGG = ITEMS.register(
      "cirno_spawn_egg", () -> new DeferredSpawnEggItem(FairySpellbook.CIRNO, 0xFFFFFF, 0xFFFFFF, new Item.Properties())
   );
   public static final DeferredHolder<Item, Item> ARCANE_CANDY = ITEMS.register("arcane_candy", ArcaneCandyItem::new);
   public static final DeferredHolder<Item, Item> ICE_FAIRY_ADVANCEMENT_ICON = ITEMS.register(
      "ice_fairy_advancement_icon", () -> new Item(new Item.Properties())
   );
   public static final DeferredRegister<AbstractSkill> SPELLS = DeferredRegister.create(SkillcastingRegistries.SKILL_REGISTRY_KEY, MOD_ID);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> FAIRY_FEAST_SPELL = SPELLS.register("fairy_feast", FairyFeastSpell::new);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> FAIRY_BLESSING_SPELL = SPELLS.register("fairy_blessing", FairyBlessingSpell::new);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> LIFE_LINK_SPELL = SPELLS.register("life_link", FairyLifeLinkSpell::new);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> LIVING_SONG_SPELL = SPELLS.register("living_song", FairyLivingSongSpell::new);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> ICE_FAIRY_SPELL = SPELLS.register("ice_fairy", IceFairySpell::new);
   public static final DeferredHolder<AbstractSkill, AbstractSpell> PERFECT_FREEZE_SPELL = SPELLS.register(PerfectFreezeSpell.NAME, PerfectFreezeSpell::new);
   public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "fairy_spellbook");
   public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FAIRY_TAB = CREATIVE_TABS.register(
      "fairy_spellbook",
      () -> CreativeModeTab.builder()
         .title(Component.translatable("itemGroup.fairy_spellbook"))
         .icon(() -> new ItemStack(CIRNO_SPAWN_EGG.get()))
         .displayItems((parameters, output) -> {
            output.accept(FAIRY_BOX.get());
            output.accept(FAIRY_DISMISS_BOOK.get());
            output.accept(CIRNO_SPAWN_EGG.get());
            output.accept(ARCANE_CANDY.get());
            SPELLS.getEntries().stream()
               .map(DeferredHolder::get)
               .map(AbstractSpell.class::cast)
               .sorted(Comparator.comparing(spell -> spell.getSchoolType().getId()))
               .forEach(spell -> acceptScroll(output, spell));
         })
         .build()
   );
   public static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, MOD_ID);
   public static final DeferredHolder<MobEffect, MobEffect> FAIRY_BLESSING_EFFECT = EFFECTS.register("fairy_blessing", FairyBlessingEffect::new);
   public static final DeferredHolder<MobEffect, MobEffect> LIFE_LINK_EFFECT = EFFECTS.register("life_link", FairyLifeLinkEffect::new);
   public static final DeferredHolder<MobEffect, MobEffect> FROST_VULNERABILITY_EFFECT = EFFECTS.register("frost_vulnerability", FrostVulnerabilityEffect::new);

   public FairySpellbook(IEventBus modBus, ModContainer container) {
      ITEMS.addAlias(ResourceLocation.fromNamespaceAndPath(MOD_ID, "magic_fairy_candy"),
         ResourceLocation.fromNamespaceAndPath(MOD_ID, "arcane_candy"));
      ENTITIES.register(modBus);
      MENUS.register(modBus);
      ITEMS.register(modBus);
      CREATIVE_TABS.register(modBus);
      SPELLS.register(modBus);
      EFFECTS.register(modBus);
      SOUNDS.register(modBus);
      modBus.addListener(this::onEntityAttributeCreation);
      modBus.addListener(MaidAttributes::onEntityAttributeModification);
      modBus.addListener(this::onBuildCreativeTab);
      modBus.addListener(FairyConfig::onConfigChanged);
      container.registerConfig(Type.COMMON, FairyConfig.SPEC);
      modBus.addListener(ModNetwork::register);
   }

   private static DeferredHolder<SoundEvent, SoundEvent> registerSound(String name) {
      return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(MOD_ID, name)));
   }

   private void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
      event.put((EntityType)TAMABLE_FAIRY.get(), TamableFairyEntity.createAttributes().build());
      event.put((EntityType)CIRNO.get(), CirnoEntity.createAttributes().build());
      event.put(LUNA.get(), LunaEntity.createAttributes().build());
      event.put(YORU.get(), YoruEntity.createAttributes().build());
      event.put(SUMMONED_FAIRY.get(), TamableFairyEntity.createAttributes().build());
      event.put(SUMMONED_CIRNO.get(), CirnoEntity.createAttributes().build());
   }

   private static void acceptScroll(CreativeModeTab.Output output, AbstractSpell spell) {
      if (spell == null) {
         return;
      }
      int minLevel = Math.max(1, spell.getMinLevel());
      int maxLevel = Math.max(minLevel, spell.getMaxLevel());
      for (int level = minLevel; level <= maxLevel; level++) {
         ItemStack stack = new ItemStack(io.redspace.ironsspellbooks.registries.ItemRegistry.SCROLL.get());
         FairyScrolls.set(spell, level, stack);
         output.accept(stack);
      }
   }

   private void onBuildCreativeTab(BuildCreativeModeTabContentsEvent event) {
      if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
         event.accept(FAIRY_BOX.get());
         event.accept(FAIRY_DISMISS_BOOK.get());
      }

      if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
         event.accept(CIRNO_SPAWN_EGG.get());
      }
   }
}
