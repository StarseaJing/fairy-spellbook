package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyAdvancements;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.config.SpellConfigParameter;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.ICastDataSerializable;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.capabilities.magic.PlayerRecasts;
import io.redspace.ironsspellbooks.capabilities.magic.RecastInstance;
import io.redspace.ironsspellbooks.capabilities.magic.RecastResult;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.capabilities.magic.SummonedEntitiesCastData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 妖精盛宴：吟唱 3 秒后召唤若干只携带随机法术卷轴的女仆妖精协助作战。
 * <p>
 * 等级 1~4 分别对应 卓越 / 稀有 / 史诗 / 传说，召唤 1~4 只，法力消耗 100/130/160/200。
 * 召唤物持续 10 分钟，再次施放（重施）可以提前把她们收回。
 */
public class FairyFeastSpell extends AbstractSpell {
   public static final int DURATION_TICKS = 12000;
   public static final int CAST_TIME_TICKS = 60;
   public static final int MIN_LEVEL = 1;
   public static final int MAX_LEVEL = 4;
   private static final TagKey<Biome> CIRNO_ENCOUNTER_BIOMES = TagKey.create(Registries.BIOME,
      ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "cirno_encounter"));
   private static final String LEGACY_CIRNO_ENCOUNTER_TAG = "FairySpellbookNextCirnoEncounter";
   private static final String LAST_CIRNO_ENCOUNTER_TAG = "FairySpellbookLastCirnoEncounter";
   private static final int LEGACY_CIRNO_ENCOUNTER_COOLDOWN_TICKS = 12000;
   private static final int CIRNO_ENCOUNTER_COOLDOWN_TICKS = 6000;
   private static final float CIRNO_ENCOUNTER_CHANCE = 0.50F;
   private static final int[] CIRNO_SPAWN_RADII = {4, 3, 2};
   private static final int[] CIRNO_SPAWN_ANGLES = {0, -45, 45, -90, 90, -135, 135, 180};
   private static final double[] CIRNO_SPAWN_HEIGHTS = {0.2, 1.2, 2.2, -0.8};

   private final ResourceLocation spellId;
   private final DefaultConfig defaultConfig;

   public FairyFeastSpell() {
      this.spellId = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "fairy_feast");
      this.defaultConfig = new DefaultConfig()
         .setMinRarity(SpellRarity.UNCOMMON)
         .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
         .setMaxLevel(MAX_LEVEL)
         .setCooldownSeconds(90.0)
         .build();
      this.baseManaCost = 100;
      this.manaCostPerLevel = 30;
      this.baseSpellPower = 1;
      this.spellPowerPerLevel = 1;
      this.castTime = CAST_TIME_TICKS;
   }

   @Override
   public ResourceLocation getSpellResource() {
      return this.spellId;
   }

   @Override
   public DefaultConfig getDefaultConfig() {
      return this.defaultConfig;
   }

   @Override
   public CastType getCastType() {
      return CastType.LONG;
   }

   @Override
   public int getManaCost(int level) {
      int base = manaForLevel(level);
      try {
         double multiplier = SpellConfigManager.getSpellConfigValue(this, SpellConfigParameter.MANA_MULTIPLIER);
         return (int)(base * multiplier);
      } catch (Exception ignored) {
         return base;
      }
   }

   /** 每级召唤的女仆妖精数量：1 级 1 只、2 级 2 只、3 级 3 只、4 级 4 只。 */
   public static int getSummonCount(int level) {
      return Math.max(1, Math.min(level, MAX_LEVEL));
   }

   private static int manaForLevel(int level) {
      return switch (Math.max(MIN_LEVEL, level)) {
         case 1 -> 100;
         case 2 -> 130;
         case 3 -> 160;
         default -> 200;
      };
   }

   @Override
   public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
      return List.of(
         Component.translatable("ui.fairy_spellbook.fairy_feast.count", getSummonCount(spellLevel)),
         Component.translatable("ui.fairy_spellbook.fairy_feast.health", SummonedFairyEntity.maxHealthForFeastLevel(spellLevel)),
         Component.translatable("ui.fairy_spellbook.fairy_feast.duration", DURATION_TICKS / 20)
      );
   }

   @Override
   public Optional<SoundEvent> getCastStartSound() {
      return Optional.of(SoundEvents.EVOKER_PREPARE_SUMMON);
   }

   @Override
   public Optional<SoundEvent> getCastFinishSound() {
      return Optional.of(SoundEvents.EVOKER_CAST_SPELL);
   }

   @Override
   public int getRecastCount(int spellLevel, LivingEntity caster) {
      return 2;
   }

   @Override
   public ICastDataSerializable getEmptyCastData() {
      return new SummonedEntitiesCastData();
   }

   @Override
   public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      return FairyHelper.spellOwnerId(caster) != null && super.checkPreCastConditions(level, spellLevel, caster, magicData);
   }

   @Override
   public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource source, MagicData magicData) {
      UUID ownerId = FairyHelper.spellOwnerId(caster);
      if (level instanceof ServerLevel serverLevel && ownerId != null) {
         this.summonFairies(serverLevel, caster, ownerId, spellLevel, source, magicData);
      }
      super.onCast(level, spellLevel, caster, source, magicData);
   }

   private void summonFairies(ServerLevel level, LivingEntity caster, UUID ownerId, int spellLevel, CastSource source, MagicData magicData) {
      // 女仆的临时召唤追踪也读取重施记录；妖精自身则由 FairySpellCaster 负责回收。
      PlayerRecasts recasts = null;
      if (caster instanceof ServerPlayer || caster instanceof EntityMaid) {
         recasts = magicData.getPlayerRecasts();
         if (recasts == null || recasts.hasRecastForSpell(this)) return;
      }

      SummonedEntitiesCastData castData = new SummonedEntitiesCastData();
      int count = getSummonCount(spellLevel);
      for (int i = 0; i < count; i++) {
         TamableFairyEntity fairy = FairyFeastLoadout.summonFairy(level, caster, ownerId, i, count, spellLevel);
         if (fairy == null || !level.addFreshEntity(fairy)) continue;
         SummonManager.initSummon(caster, fairy, DURATION_TICKS, castData);
         this.spawnSummonParticles(level, fairy);
      }

      if (recasts == null || castData.getSummons().isEmpty()) return;
      recasts.addRecast(new RecastInstance(this.getSpellId(), spellLevel, this.getRecastCount(spellLevel, caster),
         DURATION_TICKS, source, castData), magicData);
      if (caster instanceof ServerPlayer player) tryWildCirnoEncounter(level, player);
   }

   private static void tryWildCirnoEncounter(ServerLevel level, ServerPlayer player) {
      if (!level.getBiome(player.blockPosition()).is(CIRNO_ENCOUNTER_BIOMES)) {
         return;
      }
      long now = level.getServer().overworld().getGameTime();
      CompoundTag playerData = player.getPersistentData();
      CompoundTag persistent = playerData.getCompound(Player.PERSISTED_NBT_TAG);
      long lastEncounter = persistent.contains(LAST_CIRNO_ENCOUNTER_TAG)
         ? persistent.getLong(LAST_CIRNO_ENCOUNTER_TAG)
         : persistent.getLong(LEGACY_CIRNO_ENCOUNTER_TAG) - LEGACY_CIRNO_ENCOUNTER_COOLDOWN_TICKS;
      if (now < lastEncounter + CIRNO_ENCOUNTER_COOLDOWN_TICKS || player.getRandom().nextFloat() >= CIRNO_ENCOUNTER_CHANCE) {
         return;
      }
      CirnoEntity cirno = FairySpellbook.CIRNO.get().create(level);
      if (cirno == null) {
         return;
      }
      Vec3 position = findWildCirnoPosition(level, player, cirno);
      if (position == null) {
         return;
      }
      cirno.moveTo(position.x, position.y, position.z, player.getYRot(), 0.0F);
      cirno.setNoGravity(true);
      if (level.addFreshEntity(cirno)) {
         persistent.putLong(LAST_CIRNO_ENCOUNTER_TAG, now);
         persistent.remove(LEGACY_CIRNO_ENCOUNTER_TAG);
         playerData.put(Player.PERSISTED_NBT_TAG, persistent);
         FairyAdvancements.award(player, FairyAdvancements.CIRNO_ENCOUNTER);
      }
   }

   @Nullable
   private static Vec3 findWildCirnoPosition(ServerLevel level, ServerPlayer player, CirnoEntity cirno) {
      for (double height : CIRNO_SPAWN_HEIGHTS) {
         for (int radius : CIRNO_SPAWN_RADII) {
            for (int angle : CIRNO_SPAWN_ANGLES) {
               Vec3 direction = Vec3.directionFromRotation(0.0F, player.getYRot() + angle);
               Vec3 position = player.position().add(direction.x * radius, height, direction.z * radius);
               AABB bounds = cirno.getDimensions(cirno.getPose()).makeBoundingBox(position);
               if (!level.isOutsideBuildHeight(BlockPos.containing(position))
                  && bounds.maxY <= level.getMaxBuildHeight()
                  && level.hasChunksAt(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                     BlockPos.containing(bounds.maxX, bounds.maxY, bounds.maxZ))
                  && level.getWorldBorder().isWithinBounds(bounds) && level.noCollision(cirno, bounds) && !level.containsAnyLiquid(bounds)) {
                  return position;
               }
            }
         }
      }
      return null;
   }

   private void spawnSummonParticles(ServerLevel serverLevel, TamableFairyEntity fairy) {
      serverLevel.sendParticles(
         ParticleTypes.POOF, fairy.getX(), fairy.getY() + 0.8, fairy.getZ(), 10, 0.25, 0.35, 0.25, 0.02
      );
   }

   @Override
   public void onRecastFinished(ServerPlayer player, RecastInstance recast, RecastResult result, ICastDataSerializable castData) {
      // 只回收女仆妖精，避免误伤玩家或其他实体。
      if (castData instanceof SummonedEntitiesCastData data && player.level() instanceof ServerLevel serverLevel) {
         data.getSummons().removeIf(uuid -> {
            var entity = serverLevel.getEntity(uuid);
            return entity != null && !(entity instanceof SummonedFairyEntity);
         });
      }

      boolean hadSummons = castData instanceof SummonedEntitiesCastData data && !data.getSummons().isEmpty();

      // recastFinishedHelper 会把这次召唤的妖精全部收回；TIMEOUT 时如果佩戴了大召唤师护符它会返回 false，
      // 但妖精自身还有 10 分钟倒计时，时间到一样会消失。
      if (SummonManager.recastFinishedHelper(player, recast, result, castData)) {
         if (hadSummons && result == RecastResult.USED_ALL_RECASTS) {
            player.displayClientMessage(
               Component.translatable("message.fairy_spellbook.feast_recalled").withStyle(ChatFormatting.LIGHT_PURPLE), true
            );
         }

         super.onRecastFinished(player, recast, result, castData);
      }
   }
}
