package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.effect.FairyLifeLinkEffect;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.entity.spells.target_area.TargetedAreaEntity;
import io.redspace.ironsspellbooks.spells.TargetAreaCastData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * 生命联结：自然流派的稀有战斗增幅法术（只有 1 级）。
 * <p>
 * 施法方式参考铁魔法的「Fortify」：吟唱 2 秒，吟唱时在施法者周围显示作用范围的圆环，
 * 吟唱结束后让附近 32 格内所有同主的已驯服女仆妖精获得持续 1 分钟的「生命联结」；
 * 伤害分摊只在拥有同一个主人、且都带有该效果的女仆妖精之间进行。
 * 玩家、有主的女仆和女仆妖精都可以使用。
 */
public class FairyLifeLinkSpell extends AbstractSpell {
   public static final int MAX_LEVEL = 1;
   public static final int RADIUS = 32;
   public static final int CAST_TIME_TICKS = 40;
   private static final int TARGETING_COLOR = 0x57E389;

   private final ResourceLocation spellId;
   private final DefaultConfig defaultConfig;

   public FairyLifeLinkSpell() {
      this.spellId = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "life_link");
      this.defaultConfig = new DefaultConfig()
         .setMinRarity(SpellRarity.RARE)
         .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
         .setMaxLevel(MAX_LEVEL)
         .setCooldownSeconds(90.0)
         .build();
      this.baseManaCost = 100;
      this.manaCostPerLevel = 0;
      this.baseSpellPower = 1;
      this.spellPowerPerLevel = 0;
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
   public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
      return List.of(
         Component.translatable("ui.fairy_spellbook.life_link.duration", FairyLifeLinkEffect.DURATION_TICKS / 20),
         Component.translatable("ui.fairy_spellbook.life_link.radius", RADIUS)
      );
   }

   @Override
   public Optional<SoundEvent> getCastStartSound() {
      return Optional.of(SoundEvents.ENCHANTMENT_TABLE_USE);
   }

   @Override
   public Optional<SoundEvent> getCastFinishSound() {
      return Optional.of(SoundEvents.AMETHYST_BLOCK_CHIME);
   }

   @Override
   public Vector3f getTargetingColor() {
      return new Vector3f(0.34F, 0.89F, 0.54F);
   }

   @Override
   public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      UUID owner = FairyHelper.spellOwnerId(caster);
      if (owner == null || !super.checkPreCastConditions(level, spellLevel, caster, magicData)) return false;
      // 女仆不要在附近没有己方妖精时空放，也不要反复刷新仍在生效的联结。
      return !(caster instanceof EntityMaid) || !(level instanceof ServerLevel serverLevel)
         || !serverLevel.getEntitiesOfClass(TamableFairyEntity.class, caster.getBoundingBox().inflate(RADIUS),
            fairy -> isLinkedTarget(fairy, caster, owner) && !fairy.hasEffect(FairySpellbook.LIFE_LINK_EFFECT.get())).isEmpty();
   }

   /** 和 Fortify 一样：吟唱一开始就在脚下生成作用范围的圆环。 */
   @Override
   public void onServerPreCast(Level level, int spellLevel, LivingEntity entity, MagicData magicData) {
      super.onServerPreCast(level, spellLevel, entity, magicData);
      if (magicData == null) {
         return;
      }

      TargetedAreaEntity area = TargetedAreaEntity.createTargetAreaEntity(
         level, entity.position(), (float)RADIUS, TARGETING_COLOR, entity
      );
      magicData.setAdditionalCastData(new TargetAreaCastData(entity.position(), area));
   }

   @Override
   public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData magicData) {
      UUID owner = FairyHelper.spellOwnerId(entity);
      if (level instanceof ServerLevel serverLevel && owner != null) {
         List<TamableFairyEntity> fairies = serverLevel.getEntitiesOfClass(
            TamableFairyEntity.class,
            entity.getBoundingBox().inflate(RADIUS),
            fairy -> isLinkedTarget(fairy, entity, owner)
         );

         for (TamableFairyEntity fairy : fairies) {
            fairy.addEffect(
               new MobEffectInstance(
                  FairySpellbook.LIFE_LINK_EFFECT.get(),
                  FairyLifeLinkEffect.DURATION_TICKS,
                  0,
                  false,
                  false,
                  true
               ),
               entity
            );
            serverLevel.sendParticles(
               ParticleTypes.HAPPY_VILLAGER,
               fairy.getX(),
               fairy.getY() + fairy.getBbHeight() * 0.6,
               fairy.getZ(),
               16,
               0.35,
               0.45,
               0.35,
               0.04
            );
         }

         serverLevel.playSound(
            null,
            entity.getX(),
            entity.getY(),
            entity.getZ(),
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS,
            1.0F,
            0.9F + entity.getRandom().nextFloat() * 0.2F
         );

         if (entity instanceof Player player) {
            player.displayClientMessage(
               (fairies.isEmpty()
                     ? Component.translatable("message.fairy_spellbook.life_link_no_target")
                     : Component.translatable("message.fairy_spellbook.life_linked", fairies.size()))
                  .withStyle(fairies.isEmpty() ? ChatFormatting.RED : ChatFormatting.GREEN),
               true
            );
         }
      }

      super.onCast(level, spellLevel, entity, castSource, magicData);
   }

   private static boolean isLinkedTarget(TamableFairyEntity fairy, LivingEntity caster, UUID owner) {
      return fairy != null
         && fairy.isAlive()
         && fairy.isTame()
         && owner.equals(fairy.getOwnerUUID())
         && (double)fairy.distanceToSqr(caster) <= (double)(RADIUS * RADIUS);
   }
}
