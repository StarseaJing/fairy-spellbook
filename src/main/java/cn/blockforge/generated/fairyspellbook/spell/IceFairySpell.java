package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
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
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class IceFairySpell extends AbstractSpell {
   private static final int DURATION_TICKS = FairyFeastSpell.DURATION_TICKS;
   private static final ResourceLocation SPELL_ID = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "ice_fairy");
   private final DefaultConfig defaultConfig = new DefaultConfig()
      .setMinRarity(SpellRarity.RARE)
      .setSchoolResource(SchoolRegistry.ICE_RESOURCE)
      .setMaxLevel(CirnoEntity.MAX_SUMMON_LEVEL)
      .setCooldownSeconds(60.0)
      .setAllowCrafting(false)
      .build();

   public IceFairySpell() {
      this.baseManaCost = 100;
      this.manaCostPerLevel = 50;
      this.castTime = FairyFeastSpell.CAST_TIME_TICKS;
   }

   @Override
   public ResourceLocation getSpellResource() {
      return SPELL_ID;
   }

   @Override
   public DefaultConfig getDefaultConfig() {
      return this.defaultConfig;
   }

   @Override
   public boolean allowCrafting() {
      return false;
   }

   @Override
   public SpellRarity getRarity(int spellLevel) {
      return spellLevel <= 1 ? SpellRarity.RARE : spellLevel == 2 ? SpellRarity.EPIC : SpellRarity.LEGENDARY;
   }

   @Override
   public int getMinLevelForRarity(SpellRarity rarity) {
      return switch (rarity) {
         case RARE -> 1;
         case EPIC -> 2;
         case LEGENDARY -> 3;
         default -> 0;
      };
   }

   @Override
   public CastType getCastType() {
      return CastType.LONG;
   }

   @Override
   public Optional<SoundEvent> getCastStartSound() {
      return Optional.of(SoundRegistry.ICE_BLOCK_CAST.get());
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
   public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
      return List.of(
         Component.translatable("ui.fairy_spellbook.ice_fairy.health", CirnoEntity.getSummonMaxHealth(spellLevel)),
         Component.translatable("ui.fairy_spellbook.ice_fairy.duration", DURATION_TICKS / 20)
      );
   }

   @Override
   public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      if (caster instanceof EntityMaid) {
         return FairyHelper.spellOwnerId(caster) != null && (!(level instanceof ServerLevel) || findSummonPosition(level, caster) != null)
            && super.checkPreCastConditions(level, spellLevel, caster, magicData);
      }
      if (!(caster instanceof Player player)) {
         return false;
      }
      if (level instanceof ServerLevel) {
         PlayerRecasts recasts = magicData.getPlayerRecasts();
         if (recasts == null) {
            return false;
         }
         RecastInstance recast = recasts.getRecastInstance(this.getSpellId());
         if (recasts.isRecastActive(recast)) {
            if (recast.getTicksRemaining() <= this.getEffectiveCastTime(spellLevel, player)) {
               player.displayClientMessage(Component.translatable("ui.fairy_spellbook.ice_fairy.expiring"), true);
               return false;
            }
         } else if (findSummonPosition(level, player) == null) {
            sendNoSpaceMessage(player);
            return false;
         }
      }
      return super.checkPreCastConditions(level, spellLevel, caster, magicData);
   }

   @Override
   public void onCast(Level level, int spellLevel, LivingEntity caster, CastSource castSource, MagicData magicData) {
      if (level instanceof ServerLevel serverLevel && (caster instanceof ServerPlayer || caster instanceof EntityMaid)) {
         UUID ownerId = FairyHelper.spellOwnerId(caster);
         PlayerRecasts recasts = magicData.getPlayerRecasts();
         if (ownerId != null && recasts != null && !recasts.hasRecastForSpell(this)) {
            this.summonCirno(serverLevel, spellLevel, caster, ownerId, castSource, magicData, recasts);
         }
      }
      super.onCast(level, spellLevel, caster, castSource, magicData);
   }

   private void summonCirno(ServerLevel level, int spellLevel, LivingEntity caster, UUID ownerId, CastSource castSource, MagicData magicData, PlayerRecasts recasts) {
      Vec3 position = findSummonPosition(level, caster);
      if (position == null) {
         if (caster instanceof Player player) sendNoSpaceMessage(player);
         return;
      }

      CirnoEntity cirno = FairySpellbook.SUMMONED_CIRNO.get().create(level);
      if (cirno == null) {
         return;
      }

      cirno.moveTo(position.x, position.y, position.z, caster.getYRot(), 0.0F);
      cirno.setTame(true, false);
      cirno.setOwnerUUID(ownerId);
      cirno.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
      cirno.getFairyState().setAutoAttackEnabled(true);
      cirno.setRemainingSummonTicks(DURATION_TICKS);
      cirno.setNoGravity(true);
      cirno.setSummonSpellLevel(spellLevel);
      cirno.setPersistenceRequired();
      if (!level.addFreshEntity(cirno)) {
         return;
      }
      cirno.playSummonVoice();

      SummonedEntitiesCastData castData = new SummonedEntitiesCastData();
      SummonManager.initSummon(caster, cirno, DURATION_TICKS, castData);
      RecastInstance recast = new RecastInstance(this.getSpellId(), spellLevel, this.getRecastCount(spellLevel, caster), DURATION_TICKS, castSource, castData);
      recasts.addRecast(recast, magicData);
      level.sendParticles(ParticleTypes.POOF, position.x, position.y + 0.8, position.z, 10, 0.25, 0.35, 0.25, 0.02);
   }

   @Override
   public void onRecastFinished(ServerPlayer player, RecastInstance recast, RecastResult result, ICastDataSerializable castData) {
      if (castData instanceof SummonedEntitiesCastData summons) {
         summons.getSummons().removeIf(uuid -> {
            var entity = player.serverLevel().getEntity(uuid);
            return entity != null && !(entity instanceof SummonedCirnoEntity);
         });
      }
      boolean hadSummons = castData instanceof SummonedEntitiesCastData data && !data.getSummons().isEmpty();
      if (SummonManager.recastFinishedHelper(player, recast, result, castData) || result == RecastResult.TIMEOUT) {
         if (hadSummons && result == RecastResult.USED_ALL_RECASTS) {
            player.displayClientMessage(Component.translatable("message.fairy_spellbook.ice_fairy_recalled").withStyle(ChatFormatting.LIGHT_PURPLE), true);
         }
         super.onRecastFinished(player, recast, result, castData);
      }
   }

   private static void sendNoSpaceMessage(Player player) {
      player.displayClientMessage(Component.translatable("ui.fairy_spellbook.ice_fairy.no_space"), true);
   }

   @Nullable
   private static Vec3 findSummonPosition(Level level, LivingEntity caster) {
      Direction facing = caster.getDirection();
      for (Direction direction : List.of(facing, facing.getClockWise(), facing.getCounterClockWise(), facing.getOpposite(), Direction.UP)) {
         Vec3 position = caster.position().add(direction.getStepX() * 1.5, direction == Direction.UP ? 2.0 : 0.2, direction.getStepZ() * 1.5);
         AABB bounds = FairySpellbook.SUMMONED_CIRNO.get().getDimensions().makeBoundingBox(position);
         if (level.hasChunkAt(BlockPos.containing(position)) && level.getWorldBorder().isWithinBounds(bounds) && level.noCollision(bounds)) {
            return position;
         }
      }
      return null;
   }
}
