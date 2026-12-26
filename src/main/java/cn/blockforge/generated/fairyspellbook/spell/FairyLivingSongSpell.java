package cn.blockforge.generated.fairyspellbook.spell;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.config.SpellConfigManager;
import io.redspace.ironsspellbooks.api.config.SpellConfigParameter;
import io.redspace.ironsspellbooks.api.item.IScroll;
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
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 生灵颂歌：自然流派传说法术（1~3 级），法力消耗 150/200/250（对应 1/2/3 级）。
 * <p>
 * 两段施法：第一段（吟唱 3 秒，施法动作和铁魔法的黑洞一样是长吟唱动作）让周围 32 格内
 * 自己的女仆妖精开始歌唱（停止战斗、播放歌唱动画和音乐，最长 50 秒）；
 * 第二段（重施）主动取消当前歌唱。歌唱期间玩家获得夜视、每秒随歌唱妖精数量回血（每只 +1 点），
 * 法力恢复速度每只 +30%/+40%/+50%、法术冷却缩减每只 +5%/+10%/+15%（分别对应 1/2/3 级）；
 * 每只歌唱妖精还有十级生命恢复、仇恨被打断，专注停在原地面向玩家歌唱；
 * 附近的己方宠物、女仆和未在歌唱的己方女仆妖精
 * 只获得和玩家一样的加成（每秒回血、夜视、法力恢复速度与法术冷却缩减），十级生命恢复只给参与歌唱的女仆妖精。
 */
public class FairyLivingSongSpell extends AbstractSpell {
   public static final String NAME = "living_song";
   public static final int MAX_LEVEL = 3;
   /** 1~3 级的法力消耗：150/200/250。 */
   public static final int[] MANA_COST_BY_LEVEL = {150, 200, 250};
   public static final int MANA_COST = 200;
   public static final int CAST_TIME_TICKS = 60;
   public static final int CAST_RADIUS = FairyLivingSongManager.CAST_RADIUS;
   public static final int DURATION_TICKS = FairyLivingSongManager.DURATION_TICKS;
   /** 第一次施放 + 一次「主动取消」的重施。 */
   private static final int RECAST_USE_COUNT = 2;

   private final ResourceLocation spellId;
   private final DefaultConfig defaultConfig;

   public FairyLivingSongSpell() {
      this.spellId = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, NAME);
      this.defaultConfig = new DefaultConfig()
         .setMinRarity(SpellRarity.LEGENDARY)
         .setSchoolResource(SchoolRegistry.NATURE_RESOURCE)
         .setMaxLevel(MAX_LEVEL)
         .setCooldownSeconds(60.0)
         .build();
      this.baseManaCost = MANA_COST;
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
      // 和黑洞（Black Hole）一样是 LONG 型长吟唱，客户端会自动播放同款长吟唱施法动作。
      return CastType.LONG;
   }

   /** 1~3 级的法力消耗：150/200/250。 */
   public static int manaForLevel(int level) {
      int clamped = Math.max(1, Math.min(MAX_LEVEL, level));
      return MANA_COST_BY_LEVEL[clamped - 1];
   }

   @Override
   public int getManaCost(int level) {
      int base = manaForLevel(level);
      try {
         double multiplier = SpellConfigManager.getSpellConfigValue(this, SpellConfigParameter.MANA_MULTIPLIER);
         return (int)((double)base * multiplier);
      } catch (Exception ignored) {
         return base;
      }
   }

   @Override
   public int getRecastCount(int spellLevel, LivingEntity caster) {
      // 这里故意返回 0：铁魔法会给“可重施法术”禁用卷轴施放，而本模组的法术主要靠卷轴使用。
      // 第二段「主动取消」由 onCast 里手动挂的重施实例实现，这样卷轴和法术书都能正常两段施法。
      return 0;
   }

   @Override
   public ICastDataSerializable getEmptyCastData() {
      return new FairyLivingSongCastData();
   }

   @Override
   public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
      int level = FairyLivingSongManager.clampSpellLevel(spellLevel);
      return List.of(
         Component.translatable("ui.fairy_spellbook.living_song.radius", CAST_RADIUS),
         Component.translatable("ui.fairy_spellbook.living_song.duration", DURATION_TICKS / 20),
         Component.translatable(
            "ui.fairy_spellbook.living_song.mana_regen",
            Math.round(FairyLivingSongManager.manaRegenPerFairy(level) * 100.0)
         ),
         Component.translatable(
            "ui.fairy_spellbook.living_song.cdr",
            Math.round(FairyLivingSongManager.cooldownReductionPerFairy(level) * 100.0)
         ),
         Component.translatable("ui.fairy_spellbook.living_song.heal", Math.round(FairyLivingSongManager.HEAL_PER_FAIRY)),
         Component.translatable("ui.fairy_spellbook.living_song.night_vision")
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
   public boolean checkPreCastConditions(Level level, int spellLevel, LivingEntity caster, MagicData magicData) {
      if (!(caster instanceof Player player)) {
         return false;
      }

      // 已经在歌唱时，第二段（取消）不检查周围有没有妖精。
      if (magicData != null && magicData.getPlayerRecasts() != null && magicData.getPlayerRecasts().hasRecastForSpell(this)) {
         return true;
      }

      if (!(level instanceof ServerLevel serverLevel)) {
         return false;
      }

      if (!(player instanceof ServerPlayer serverPlayer)) {
         return false;
      }

      List<TamableFairyEntity> singers = FairyLivingSongManager.findSingers(serverLevel, serverPlayer);
      if (singers.isEmpty()) {
         player.displayClientMessage(
            Component.translatable("message.fairy_spellbook.living_song_no_target").withStyle(ChatFormatting.RED), true
         );
         return false;
      }

      return true;
   }

   @Override
   public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData magicData) {
      if (level instanceof ServerLevel serverLevel && entity instanceof ServerPlayer player && magicData != null) {
         PlayerRecasts recasts = magicData.getPlayerRecasts();
         if (recasts != null && recasts.hasRecastForSpell(this)) {
            // 第二段施法：主动取消当前歌唱。重施的递减与冷却结算交给铁魔法自己处理。
            // 这里不回收卷轴——用卷轴取消时铁魔法会在本次施法后照常扣掉一张卷轴。
            FairyLivingSongManager.stopSong(player, false);
            player.displayClientMessage(
               Component.translatable("message.fairy_spellbook.living_song_stopped").withStyle(ChatFormatting.GRAY), true
            );
         } else {
            List<TamableFairyEntity> singers = FairyLivingSongManager.findSingers(serverLevel, player);
            if (!singers.isEmpty() && FairyLivingSongManager.startSong(serverLevel, player, singers, spellLevel)) {
               // 用卷轴起唱时，铁魔法在这次施法结束后会立刻扣掉手里的卷轴；
               // 先补回一张，让同一张卷轴能用来做第二段「取消」，等歌唱结束（取消或自然结束）再扣。
               boolean scrollPreserved = false;
               if (castSource == CastSource.SCROLL && !player.isCreative()) {
                  ItemStack castingItem = magicData.getPlayerCastingItem();
                  if (castingItem != null && !castingItem.isEmpty() && castingItem.getItem() instanceof IScroll) {
                     castingItem.grow(1);
                     scrollPreserved = true;
                  }
               }

               FairyLivingSongCastData data = new FairyLivingSongCastData();
               for (TamableFairyEntity fairy : singers) {
                  data.addFairy(fairy.getUUID());
               }

               if (recasts != null) {
                  RecastInstance recast = new RecastInstance(
                     this.getSpellId(),
                     Math.max(1, spellLevel),
                     RECAST_USE_COUNT,
                     DURATION_TICKS,
                     castSource,
                     data
                  );
                  recasts.addRecast(recast, magicData);
               }

               if (scrollPreserved) {
                  FairyLivingSongManager.markScrollPreserved(player);
               }

               player.displayClientMessage(
                  Component.translatable("message.fairy_spellbook.living_song_started", singers.size()).withStyle(ChatFormatting.GREEN), true
               );
            }
         }
      }

      super.onCast(level, spellLevel, entity, castSource, magicData);
   }

   @Override
   public void onRecastFinished(ServerPlayer player, RecastInstance recast, RecastResult result, ICastDataSerializable castData) {
      // 重施超时、取消、被驱散等任何情况：结束歌唱并恢复玩家属性。
      // 主动取消时卷轴已由铁魔法扣过；这里若还有没扣的保留卷轴（如超时结束），会补扣一张。
      FairyLivingSongManager.stopSong(player, true);
      super.onRecastFinished(player, recast, result, castData);
   }
}
