package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.config.spell_config.DefaultConfig;
import io.redspace.ironsspellbooks.registries.SchoolRegistry;
import io.redspace.ironsspellbooks.spells.AbstractSpell;
import io.redspace.skillcasting.cast.CastSource;
import io.redspace.skillcasting.cast.CastType;
import io.redspace.ironsspellbooks.spells.SpellRarity;
import io.redspace.skillcasting.recast.RecastResult;
import io.redspace.skillcasting.recast.RecastConfig;
import io.redspace.skillcasting.summon.SummonManager;
import io.redspace.skillcasting.summon.SummonedEntitiesCastData;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.skillcasting.cast.CastContext;
import io.redspace.skillcasting.cast.CastEndReason;
import io.redspace.skillcasting.registry.SkillcastingComponentTypes;
import io.redspace.skillcasting.component.TargetedEntitiesData;
import io.redspace.skillcasting.skill.PlayableSound;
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
   public Optional<PlayableSound> provideCastStartSound(CastContext context) {
      return PlayableSound.standard(SoundRegistry.ICE_BLOCK_CAST.get()).toOpt();
   }

   @Override
   public Optional<PlayableSound> provideOnCastSound(CastContext context) {
      return PlayableSound.standard(SoundEvents.EVOKER_CAST_SPELL).toOpt();
   }

   @Override
   public Optional<RecastConfig> provideRecastConfig(CastContext context) {
      return Optional.of(new RecastConfig(2, DURATION_TICKS));
   }

   @Override
   public List<MutableComponent> getUniqueInfo(CastContext context) {
      int spellLevel = context.getSkillLevel();
      return List.of(
         Component.translatable("ui.fairy_spellbook.ice_fairy.health", CirnoEntity.getSummonMaxHealth(spellLevel)),
         Component.translatable("ui.fairy_spellbook.ice_fairy.duration", DURATION_TICKS / 20)
      );
   }

   @Override
   public boolean checkPreCastConditions(CastContext context) {
      if (!(context.entityOwner() instanceof LivingEntity caster)
         || !(caster instanceof Player || caster instanceof EntityMaid) || FairyHelper.spellOwnerId(caster) == null) return false;
      var recast = context.getSkillcastingData().recasts().get(this);
      if (recast != null) {
         if (recast.ticksRemaining() > context.getOrDefault(SkillcastingComponentTypes.CAST_TIME, castTime)) return true;
         if (caster instanceof Player player) player.displayClientMessage(Component.translatable("ui.fairy_spellbook.ice_fairy.expiring"), true);
         return false;
      }
      if (findSummonPosition(context.level(), caster) != null) return true;
      if (caster instanceof Player player) sendNoSpaceMessage(player);
      return false;
   }

   @Override
   public void onCast(ServerLevel level, CastContext context) {
      if (!(context.entityOwner() instanceof LivingEntity caster) || context.getSkillcastingData().recasts().hasRecast(this)) return;
      UUID ownerId = FairyHelper.spellOwnerId(caster);
      if (ownerId == null) return;
      int spellLevel = context.getSkillLevel();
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
      cirno.setNoGravity(true);
      cirno.setSummonSpellLevel(spellLevel);
      cirno.setPersistenceRequired();
      if (SummonManager.summon(context, cirno, DURATION_TICKS) == null) return;
      cirno.playSummonVoice();
      level.sendParticles(ParticleTypes.POOF, position.x, position.y + 0.8, position.z, 10, 0.25, 0.35, 0.25, 0.02);
   }

   @Override
   public void onRecastFinished(CastContext context, RecastResult result) {
      SummonManager.dismissRecastSummons(context, result);
      if (result == RecastResult.USED_ALL_RECASTS && context.entityOwner() instanceof ServerPlayer player) {
         player.displayClientMessage(Component.translatable("message.fairy_spellbook.ice_fairy_recalled").withStyle(ChatFormatting.LIGHT_PURPLE), true);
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
