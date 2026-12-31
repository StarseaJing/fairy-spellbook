package cn.blockforge.generated.fairyspellbook.config;

import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.ConfigValue;
import net.neoforged.neoforge.common.ModConfigSpec.DoubleValue;
import net.neoforged.neoforge.common.ModConfigSpec.IntValue;
import net.neoforged.fml.event.config.ModConfigEvent;

/**
 * 配置文件：config/fairy_spellbook-common.toml
 */
public final class FairyConfig {
   public static final ModConfigSpec SPEC;
   private static final ConfigValue<List<? extends String>> SPELL_BLACKLIST;
   private static volatile SpellBlacklist blacklist = SpellBlacklist.compile(SpellBlacklist.DEFAULTS);
   public static final DoubleValue TAME_CHANCE;
   public static final IntValue HEAL_AMOUNT;
   public static final IntValue CAST_INTERVAL_TICKS;
   public static final DoubleValue COOLDOWN_MULTIPLIER;
   public static final DoubleValue SPELL_POWER_MULTIPLIER;
   public static final DoubleValue FOLLOW_DISTANCE;
   public static final DoubleValue TELEPORT_DISTANCE;
   public static final DoubleValue FOLLOW_SPEED_MULTIPLIER;
   public static final DoubleValue COMBAT_DISTANCE;
   public static final DoubleValue MELEE_DASH_SPEED_MULTIPLIER;
   public static final DoubleValue ORBIT_SPEED_MULTIPLIER;
   public static final IntValue ORBIT_DIRECTION_FLIP_TICKS;
   public static final DoubleValue AUTO_ATTACK_RANGE;
   private static final ConfigValue<List<? extends String>> AUTO_ATTACK_BLACKLIST;
   public static final IntValue DEFAULT_WANDER_RADIUS;
   public static final DoubleValue SELF_HEAL_THRESHOLD;
   public static final DoubleValue ALLY_HEAL_THRESHOLD;
   public static final ConfigValue<String> FEAST_POOL_RANGED;
   public static final ConfigValue<String> FEAST_POOL_MELEE;
   public static final ConfigValue<String> FEAST_POOL_SELF_BUFF;
   public static final ConfigValue<String> FEAST_POOL_HEAL;
   public static final ConfigValue<String> FEAST_POOL_BOOST;
   public static final ConfigValue<String> FEAST_POOL_SELF_HEAL;

   private FairyConfig() {
   }

   public static void onConfigChanged(ModConfigEvent event) {
      if (event.getConfig().getSpec() == SPEC && !(event instanceof ModConfigEvent.Unloading)) {
         blacklist = SpellBlacklist.compile(SPELL_BLACKLIST.get());
      }
   }

   public static boolean isBlacklisted(String spellId) {
      return blacklist.matches(spellId);
   }

   public static boolean isAutoAttackBlacklisted(EntityType<?> type) {
      return AUTO_ATTACK_BLACKLIST.get().contains(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
   }

   static {
      Builder builder = new Builder();
      builder.comment("驯服相关").push("taming");
      TAME_CHANCE = builder.comment("每次用驯服物品喂妖精成功驯服一只妖精的概率。")
         .defineInRange("tameChance", 0.25, 0.0, 1.0);
      HEAL_AMOUNT = builder.comment(
            "驯服后，手持奥术糖果右键未满血的妖精，会消耗一颗并恢复这么多点生命值（默认 4，也就是 2 颗心）。",
            "妖精满血时右键不会消耗物品，照常打开它的界面。")
         .defineInRange("healAmount", 4, 1, 100);
      builder.pop();

      builder.comment("施法相关").push("casting");
      SPELL_BLACKLIST = builder.comment("妖精禁用的法术。支持完整 ID 或 regex: 开头的整串正则，空列表表示不限制。")
         .defineListAllowEmpty(List.of("spellBlacklist"), () -> SpellBlacklist.DEFAULTS, value -> value instanceof String);
      CAST_INTERVAL_TICKS = builder.comment("同一只妖精两次施法之间至少隔多少 tick（20 tick = 1 秒）。")
         .defineInRange("castIntervalTicks", 20, 5, 2400);
      COOLDOWN_MULTIPLIER = builder.comment("法术冷却倍率：")
         .defineInRange("cooldownMultiplier", 1.0, 0.0, 10.0);
      SPELL_POWER_MULTIPLIER = builder.comment("法术强度倍率：")
         .defineInRange("spellPowerMultiplier", 1.0, 0.0, 10.0);
      builder.pop();

      builder.comment("行为相关").push("behaviour");
      FOLLOW_DISTANCE = builder.comment("驯服后的妖精离主人超过这个距离（格）就会飞回主人身边，默认 4.0。")
         .defineInRange("followDistance", 4.0, 2.0, 128.0);
      TELEPORT_DISTANCE = builder.comment("跟随时离主人超过这个距离（格）会传送回来。战斗时会为追击和环绕留出距离，目标离主人超过 48 格则停止追击。")
         .defineInRange("teleportDistance", 20.0, 4.0, 256.0);
      SELF_HEAL_THRESHOLD = builder.comment("妖精自身血量比例低于这个值时，使用「自愈」模式的法术，默认 0.9。")
         .defineInRange("selfHealThreshold", 0.9, 0.0, 1.0);
      ALLY_HEAL_THRESHOLD = builder.comment("主人或主人的其它驯服生物血量比例低于这个值时，使用「治疗」模式的法术治疗它们（优先主人），默认 1.0。")
         .defineInRange("allyHealThreshold", 1.0, 0.0, 1.0);
      FOLLOW_SPEED_MULTIPLIER = builder.comment("驯服后的妖精超出跟随距离、飞回主人身边时的飞行速度倍率：1.0 是原本速度，默认 4.0。")
         .defineInRange("followSpeedMultiplier", 4.0, 0.1, 10.0);
      COMBAT_DISTANCE = builder.comment("战斗时妖精想和敌人保持的距离（格），默认 7.0。")
         .defineInRange("combatDistance", 7.0, 1.0, 32.0);
      MELEE_DASH_SPEED_MULTIPLIER = builder.comment("近战模式下妖精冲向敌人时的速度倍率，相对平常的飞行速度，默认 12.0。")
         .defineInRange("meleeDashSpeedMultiplier", 12.0, 1.0, 20.0);
      ORBIT_SPEED_MULTIPLIER = builder.comment("战斗时绕着敌人横向环绕的速度倍率，相对平常的飞行速度，默认 4.0。")
         .defineInRange("orbitSpeedMultiplier", 4.0, 1.0, 10.0);
      AUTO_ATTACK_RANGE = builder.comment("界面上打开「主动攻击」以后，妖精主动找敌对怪物战斗的搜索范围（格），默认 16.0。")
         .defineInRange("autoAttackRange", 16.0, 4.0, 48.0);
      AUTO_ATTACK_BLACKLIST = builder.comment("主动索敌时忽略的生物类型，填写完整实体 ID，例如 minecraft:zombie。空列表表示不限制。")
         .defineListAllowEmpty(List.of("autoAttackBlacklist"), () -> List.of("touhou_little_maid:fairy", "touhou_little_maid_spell:stellar_witch"),
            value -> value instanceof String id && id.contains(":") && ResourceLocation.tryParse(id) != null);
      DEFAULT_WANDER_RADIUS = builder.comment("新驯服的妖精默认的游荡半径（格），默认 10。")
         .defineInRange("defaultWanderRadius", 10, 4, 64);
      ORBIT_DIRECTION_FLIP_TICKS = builder.comment("环绕时每隔多少 tick 掉头换一次方向（20 tick = 1 秒）。默认 40。")
         .defineInRange("orbitDirectionFlipTicks", 40, 10, 400);
      builder.pop();

      builder.comment("妖精盛宴：召唤出的女仆妖精每个法术槽位从下面这些池子里随机抽法术和卷轴等级")
         .push("fairyFeast");
      FEAST_POOL_RANGED = builder.comment(
            "抽到一类的法术时，对应法术槽会自动设为对应的模式。",
            "战斗槽位「远程」模式随机池：")
         .define(
            "rangedPool",
            "irons_spellbooks:sonic_boom,irons_spellbooks:sculk_tentacles,irons_spellbooks:eldritch_blast,irons_spellbooks:acid_orb,irons_spellbooks:poison_arrow,irons_spellbooks:earthquake,irons_spellbooks:firefly_swarm,irons_spellbooks:poison_breath,irons_spellbooks:poison_splash,irons_spellbooks:root,irons_spellbooks:electrocute,irons_spellbooks:chain_lightning,irons_spellbooks:lightning_lance,irons_spellbooks:ball_lightning,irons_spellbooks:lightning_bolt,irons_spellbooks:icicle,irons_spellbooks:cone_of_cold,irons_spellbooks:ice_block,irons_spellbooks:frost_step,irons_spellbooks:ray_of_frost,irons_spellbooks:ice_spikes,irons_spellbooks:snowball,irons_spellbooks:wither_skull,irons_spellbooks:ray_of_siphoning,irons_spellbooks:blood_slash,irons_spellbooks:blood_needles,irons_spellbooks:acupuncture,irons_spellbooks:blood_step,irons_spellbooks:devour,irons_spellbooks:firecracker,irons_spellbooks:fang_strike,irons_spellbooks:lob_creeper,irons_spellbooks:chain_creeper,irons_spellbooks:arrow_volley,irons_spellbooks:wisp,irons_spellbooks:guiding_bolt,irons_spellbooks:sunbeam,irons_spellbooks:teleport,irons_spellbooks:magic_missile,irons_spellbooks:starfall,irons_spellbooks:magic_arrow,irons_spellbooks:dragon_breath,irons_spellbooks:gravity_fissure,irons_spellbooks:firebolt,irons_spellbooks:fireball,irons_spellbooks:magma_bomb,irons_spellbooks:flaming_barrage,irons_spellbooks:scorch,irons_spellbooks:blaze_storm,irons_spellbooks:fire_breath,irons_spellbooks:fire_arrow,traveloptics:flood_slash,traveloptics:hydroshot,traveloptics:aqua_missiles,traveloptics:coral_barrage,traveloptics:bubble_spray,traveloptics:ashen_breath,traveloptics:death_laser,traveloptics:orbital_void,traveloptics:void_eruption,traveloptics:blood_howl,traveloptics:serpentide,apprenticecodex:combustion_jet,apprenticecodex:magic_spear,apprenticecodex:thermal_process,apprenticecodex:inscrible_ice,apprenticecodex:sky_edge,apprenticecodex:bullet_stream,apprenticecodex:breaching_enemy,apprenticecodex:shock,apprenticecodex:dual_acrobat,apprenticecodex:lightning_arrow,apprenticecodex:illuminate_stellar,apprenticecodex:unite_luna,apprenticecodex:sacred_arrow,apprenticecodex:lock_on_ray,apprenticecodex:arcane_beam,apprenticecodex:arcane_blast,apprenticecodex:blood_brand,apprenticecodex:bloody_arrow,apprenticecodex:echo_arrow,apprenticecodex:lethal_assault,apprenticecodex:tiro_volley,iss_magicfromtheeast:dragon_glide,iss_magicfromtheeast:jade_judgement,iss_magicfromtheeast:sword_dance,iss_magicfromtheeast:nephrite_slash,iss_magicfromtheeast:jade_bullet,iss_magicfromtheeast:soul_catalyst,iss_magicfromtheeast:calamity_cut,iss_magicfromtheeast:phantom_charge,iss_magicfromtheeast:anchoring_kunai,iss_magicfromtheeast:splitting_shuriken,alshanex_familiars:harp_symphony,alshanex_familiars:explosion_melody,alshanex_familiars:music_bolt,alshanex_familiars:sonata,alshanex_familiars:birds_spell,alshanex_familiars:lullaby,alshanex_familiars:megido,alshanex_familiars:fire_fist,farmers_spell:chaos_slash,farmers_spell:white_case_bloom,legendary_spellbooks:annihilation_arrow,legendary_spellbooks:annihilation_shockwave,legendary_spellbooks:annihilation_beam,legendary_spellbooks:possessed_soul_blade,legendary_spellbooks:hematite_trishula,legendary_spellbooks:glacier_eruption,legendary_spellbooks:cloud_ring,legendary_spellbooks:cloud_rail,legendary_spellbooks:nimbus_array,legendary_spellbooks:triple_nimbus_array,legendary_spellbooks:thunder_fanburst,legendary_spellbooks:quad_tornado,legendary_spellbooks:tornado,legendary_spellbooks:energy_beam,legendary_spellbooks:cumulo_chardge,iss_elden_ring:comet,iss_elden_ring:glintstone,iss_elden_ring:glintstone_icecrag,iss_elden_ring:adulas_moonblade,iss_elden_ring:stars_of_ruin,iss_elden_ring:comet_azur,iss_elden_ring:star_shower,iss_elden_ring:carian_phalanx,iss_elden_ring:spiral_shard,peyroscythe:death_smoke,peyroscythe:frost_hell,peyroscythe:glacier,peyroscythe:icy_comet_rain,peyroscythe:holy_lance,peyroscythe:nero_holy_ray,peyroscythe:black_fireball,painting_spell:earth_ridge,painting_spell:boneless_fire,painting_spell:gathering_thunder,painting_spell:frost_intent,painting_spell:twin_hook_maw,elder_tales:penetrating_blood,elder_tales:fire_flying_sword,elder_tales:break,elder_tales:gods_punish,touhou_little_maid_spell:magic_shotgun,touhou_little_maid_spell:astral_foresight,touhou_little_maid_spell:starfall_modified,touhou_little_maid_spell:teleport_modified,touhou_little_maid_spell:triple_star_arrow,discerning_the_eldritch:glacial_cleave,discerning_the_eldritch:blades_of_rancor,discerning_the_eldritch:libras_judgement,discerning_the_eldritch:zealous_harbinger,discerning_the_eldritch:ravenous_revenant,winefoxs_spellbooks:foxshade_wisps,winefoxs_spellbooks:foxshade_ambush,winefoxs_spellbooks:tipsy_mist,winefoxs_spellbooks:vintners_bomb");
      FEAST_POOL_MELEE = builder.comment("战斗槽位「近战」模式随机池：")
         .define(
            "meleePool",
            "irons_spellbooks:stomp,irons_spellbooks:ascension,irons_spellbooks:shockwave,irons_spellbooks:frostwave,irons_spellbooks:fang_ward,irons_spellbooks:divine_smite,irons_spellbooks:shadow_slash,irons_spellbooks:flaming_strike,irons_spellbooks:heat_surge,irons_spellbooks:raise_hell,apprenticecodex:moonlight,apprenticecodex:higanbana,apprenticecodex:thermal_slice,apprenticecodex:slash_blade,apprenticecodex:shiden,apprenticecodex:fujin,apprenticecodex:catch_flame,iss_magicfromtheeast:soul_burst,alshanex_familiars:ice_age,legendary_spellbooks:overgrown_shockwave,elder_tales:flaming_strike_up,touhou_little_maid_spell:star_shadow_strike,discerning_the_eldritch:soul_slice,discerning_the_eldritch:soul_set_ablaze,discerning_the_eldritch:vein_ripper");
      FEAST_POOL_SELF_BUFF = builder.comment("战斗槽位「增幅」模式随机池：")
         .define(
            "selfBuffPool",
            "irons_spellbooks:abyssal_shroud,irons_spellbooks:oakskin,irons_spellbooks:charge,irons_spellbooks:heartstop,irons_spellbooks:evasion,fairy_spellbook:life_link");
      FEAST_POOL_HEAL = builder.comment("辅助槽位「治疗」模式随机池：")
         .define("healPool", "irons_spellbooks:blessing_of_life,irons_spellbooks:healing_circle");
      FEAST_POOL_BOOST = builder.comment("辅助槽位「加成」模式随机池：")
         .define("boostPool", "irons_spellbooks:fortify,irons_spellbooks:haste,fairy_spellbook:fairy_blessing");
      FEAST_POOL_SELF_HEAL = builder.comment("辅助槽位「自愈」模式随机池：")
         .define("selfHealPool", "irons_spellbooks:heal");
      builder.pop();

      SPEC = builder.build();
   }
}
