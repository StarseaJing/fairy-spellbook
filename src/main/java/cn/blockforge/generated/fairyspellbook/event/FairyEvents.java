package cn.blockforge.generated.fairyspellbook.event;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.ai.FairyPacifyGoal;
import cn.blockforge.generated.fairyspellbook.api.FairySuppressionZone;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyAdvancements;
import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.effect.FairyBlessingEffect;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.EntityFairy;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.effect.AbyssalShroudEffect;
import io.redspace.ironsspellbooks.effect.EvasionEffect;
import io.redspace.ironsspellbooks.registries.MobEffectRegistry;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.registries.MissingMappingsEvent;

@EventBusSubscriber(
   modid = "fairy_spellbook",
   bus = Bus.FORGE
)
public final class FairyEvents {
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final float CIRNO_FAIRY_DAMAGE_MULTIPLIER = 0.65F;
   /** 防止「生命联结」分摊伤害时递归触发自己，导致伤害被无限分摊。 */
   private static boolean lifeLinkSharing = false;
   // 仅在服务端主线程维护。按世界记录已加载妖精，换主或增减效果无需等待索引更新。
   private static final Map<ServerLevel, Set<TamableFairyEntity>> LOADED_FAIRIES = new WeakHashMap<>();

   private FairyEvents() {
   }

   public static boolean isTamingItem(ItemStack stack) {
      return stack.is(FairySpellbook.ARCANE_CANDY.get());
   }

   @SubscribeEvent
   public static void onMissingMappings(MissingMappingsEvent event) {
      for (MissingMappingsEvent.Mapping<net.minecraft.world.item.Item> mapping : event.getMappings(Registries.ITEM, FairySpellbook.MOD_ID)) {
         if ("magic_fairy_candy".equals(mapping.getKey().getPath())) {
            mapping.remap(FairySpellbook.ARCANE_CANDY.get());
         }
      }
   }

   @SubscribeEvent
   public static void onEntityLeave(EntityLeaveLevelEvent event) {
      if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof TamableFairyEntity fairy) {
         Set<TamableFairyEntity> fairies = LOADED_FAIRIES.get(level);
         if (fairies != null) fairies.remove(fairy);
      }
   }

   @SubscribeEvent
   public static void onEntityJoin(EntityJoinLevelEvent event) {
      if (event.getLevel() instanceof ServerLevel level && event.getEntity() instanceof TamableFairyEntity fairy) {
         LOADED_FAIRIES.computeIfAbsent(level, ignored -> Collections.newSetFromMap(new WeakHashMap<>())).add(fairy);
      }
      if (!event.getLevel().isClientSide && event.getEntity() instanceof EntityFairy wildFairy) {
         // Goal 不随 NBT 保存。区块重载后检查实际目标集合，而不是上次加载留下的标记。
         if (wildFairy.goalSelector.getAvailableGoals().stream().noneMatch(goal -> goal.getGoal() instanceof FairyPacifyGoal)) {
            wildFairy.goalSelector.addGoal(0, new FairyPacifyGoal(wildFairy));
         }
      }
   }

   @SubscribeEvent
   public static void onEntityInteract(EntityInteract event) {
      if (event.getTarget() instanceof EntityFairy wildFairy) {
         ItemStack held = event.getItemStack();
         if (isTamingItem(held)) {
            Player player = event.getEntity();
            Level level = player.level();
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
            if (level instanceof ServerLevel serverLevel && wildFairy.isAlive()) {
               double chance = (Double)FairyConfig.TAME_CHANCE.get();
               boolean success = serverLevel.getRandom().nextDouble() < chance;
               TamableFairyEntity tamed = success ? TamableFairyEntity.convertFromWild(wildFairy, player, serverLevel) : null;
               if (success && tamed == null) {
                  return; // 入世失败不消耗驯服物品；正常概率失败仍消耗。
               }
               if (!player.getAbilities().instabuild) {
                  held.shrink(1);
               }
               if (tamed == null) {
                  serverLevel.sendParticles(ParticleTypes.SMOKE, wildFairy.getX(), wildFairy.getY() + 0.7, wildFairy.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
                  return;
               }

               serverLevel.sendParticles(ParticleTypes.HEART, tamed.getX(), tamed.getY() + 0.7, tamed.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
               FairyAdvancements.award(player, FairyAdvancements.FAIRY_CONTRACT);
               player.displayClientMessage(Component.translatable("message.fairy_spellbook.tamed").withStyle(ChatFormatting.LIGHT_PURPLE), true);
               return;
            }
         }
      }
   }

   @SubscribeEvent
   public static void onLivingDeath(LivingDeathEvent event) {
      if (event.getEntity() instanceof TamableFairyEntity fairy && !fairy.level().isClientSide) {
         FairyState state = fairy.getFairyState();
         FairySpellCaster.interruptContinuousCast(fairy, state, fairy.level().getGameTime());
         FairySpellCaster.interruptMultiCast(fairy, state, fairy.level().getGameTime());
         if (fairy.level() instanceof ServerLevel serverLevel) {
            FairySpellCaster.recallSummons(fairy, state, serverLevel, serverLevel.getGameTime());
         }

         // 法术召唤出来的妖精是临时召唤物，死亡时不掉落她身上的随机卷轴和装备。
         if (fairy.isSummonedFairy()) {
            try {
               SummonManager.removeSummon(fairy);
            } catch (Exception ignored) {
            }

            return;
         }

         // 固定技能组的妖精（琪露诺）不掉落技能卷轴，她的技能组由实体自己固定维护。
         if (!fairy.hasFixedSpellLoadout()) {
            for (int slot = 0; slot < state.getSpellSlotCount(); slot++) {
               ItemStack stack = state.getSpell(slot);
               if (!stack.isEmpty()) {
                  state.setSpell(slot, ItemStack.EMPTY);
                  fairy.spawnAtLocation(stack);
               }
            }
         }

         for (EquipmentSlot slotx : ARMOR_SLOTS) {
            ItemStack stack = fairy.getItemBySlot(slotx);
            if (!stack.isEmpty()) {
               fairy.setItemSlot(slotx, ItemStack.EMPTY);
               fairy.spawnAtLocation(stack);
            }
         }

         return;
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void onCirnoKill(LivingDeathEvent event) {
      LivingEntity victim = event.getEntity();
      if (!(victim.level() instanceof ServerLevel level)) {
         return;
      }

      DamageSource source = event.getSource();
      Entity attacker = source.getEntity();
      Entity direct = source.getDirectEntity();
      if ((attacker == null || attacker == direct) && direct instanceof Projectile projectile) {
         attacker = projectile.getOwner();
      }
      if (attacker instanceof CirnoEntity cirno && cirno.level() == level && FairyHelper.isCombatAlive(cirno)
         && (victim instanceof Enemy || victim == cirno.getTarget()) && !FairyHelper.isAlly(cirno, victim)) {
         cirno.playKillVoice();
      }
   }

   @SubscribeEvent
   public static void onLivingAttack(LivingAttackEvent event) {
      LivingEntity target = event.getEntity();
      if (!target.level().isClientSide) {
         DamageSource source = event.getSource();
         Entity causing = source.getEntity();
         Entity direct = source.getDirectEntity();
         boolean involvesFairy = target instanceof TamableFairyEntity || causing instanceof TamableFairyEntity || direct instanceof TamableFairyEntity;
         if (involvesFairy) {
            boolean ownerlessFairy = target instanceof TamableFairyEntity targetFairy && !targetFairy.isTame()
               || causing instanceof TamableFairyEntity causingFairy && !causingFairy.isTame()
               || direct instanceof TamableFairyEntity directFairy && !directFairy.isTame();
            if (!ownerlessFairy && FairyAlliance.isFriendlyDamage(target, causing, direct)) {
               event.setCanceled(true);
               return;
            }
         }

         if (target instanceof TamableFairyEntity fairy && tryDodgeFairyAttack(fairy, source)) {
            event.setCanceled(true);
            return;
         }

         // 妖精的祝福：免疫坠落伤害。
         if (target.hasEffect(FairySpellbook.FAIRY_BLESSING_EFFECT.get()) && source.is(DamageTypeTags.IS_FALL)) {
            event.setCanceled(true);
         }
      }
   }

   // 在护甲减伤和生命联结分摊后只放大夜自身承受的神圣伤害。
   @SubscribeEvent
   public static void onYoruHolyDamage(LivingDamageEvent event) {
      if (event.getEntity() instanceof YoruEntity yoru && !yoru.level().isClientSide && YoruEntity.isHolyDamage(event.getSource())) {
         event.setAmount(event.getAmount() * 1.30F);
      }
   }

   @SubscribeEvent(priority = EventPriority.LOWEST)
   public static void onYoruBloodDamage(LivingDamageEvent event) {
      LivingEntity target = event.getEntity();
      if (target.level().isClientSide || !(event.getSource() instanceof SpellDamageSource source)) {
         return;
      }

      YoruEntity yoru = getYoruBloodCaster(source);
      if (yoru != null && yoru.isAlive() && !FairyHelper.isAlly(yoru, target)) {
         float damage = Math.min(event.getAmount(), target.getHealth());
         if (damage > 0.0F) {
            yoru.heal(damage * 0.25F);
         }
      }
   }

   private static YoruEntity getYoruBloodCaster(SpellDamageSource source) {
      if (!SchoolRegistry.BLOOD_RESOURCE.equals(source.spell().getSchoolType().getId())) {
         return null;
      }
      Entity attacker = source.getEntity();
      if (!(attacker instanceof YoruEntity) && source.getDirectEntity() instanceof Projectile projectile) {
         attacker = projectile.getOwner();
      }
      return attacker instanceof YoruEntity yoru ? yoru : null;
   }

   @SubscribeEvent
   public static void onLivingFall(LivingFallEvent event) {
      if (event.getEntity().hasEffect(FairySpellbook.FAIRY_BLESSING_EFFECT.get())) {
         event.setCanceled(true);
      }
   }

   /** 妖精的祝福：免疫中毒和凋零，不让这两个负面效果挂到身上。 */
   @SubscribeEvent
   public static void onEffectApplicable(MobEffectEvent.Applicable event) {
      if (event.getEntity().level().isClientSide) {
         return;
      }

      if (!event.getEntity().hasEffect(FairySpellbook.FAIRY_BLESSING_EFFECT.get())) {
         return;
      }

      MobEffectInstance instance = event.getEffectInstance();
      if (instance == null) {
         return;
      }

      MobEffect effect = instance.getEffect();
      if (effect == MobEffects.POISON || effect == MobEffects.WITHER) {
         event.setResult(Event.Result.DENY);
      }
   }

   @SubscribeEvent
   public static void onProjectileImpact(ProjectileImpactEvent event) {
      HitResult hit = event.getRayTraceResult();
      if (!(hit instanceof EntityHitResult entityHit)) {
         return;
      }

      Entity hitEntity = entityHit.getEntity();
      if (hitEntity.level().isClientSide) {
         return;
      }

      if (hitEntity instanceof TamableFairyEntity fairy) {
         DamageSource source = fairy.damageSources().indirectMagic(event.getProjectile(), event.getProjectile().getOwner());
         if (tryDodgeFairyAttack(fairy, source)) {
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
            return;
         }
      }

      if (hitEntity instanceof LivingEntity living && tryDeflectByBlessing(living, event.getProjectile())) {
         event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
      }
   }

   /** 妖精的祝福：按等级概率把射向目标的弹射物弹开。 */
   private static boolean tryDeflectByBlessing(LivingEntity target, Projectile projectile) {
      MobEffectInstance blessing = target.getEffect(FairySpellbook.FAIRY_BLESSING_EFFECT.get());
      if (blessing == null) {
         return false;
      }

      double chance = FairyBlessingEffect.deflectChance(blessing.getAmplifier());
      if (target.getRandom().nextDouble() >= chance) {
         return false;
      }

      Vec3 velocity = projectile.getDeltaMovement();
      double dx = projectile.getX() - target.getX();
      double dz = projectile.getZ() - target.getZ();
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      if (horizontal < 1.0E-4) {
         dx = -velocity.x;
         dz = -velocity.z;
         horizontal = Math.sqrt(dx * dx + dz * dz);
      }

      if (horizontal < 1.0E-4) {
         dx = 1.0;
         dz = 0.0;
         horizontal = 1.0;
      }

      double nx = dx / horizontal;
      double nz = dz / horizontal;
      double speed = Math.max(0.35, Math.min(2.5, velocity.length() * 0.9));
      projectile.setDeltaMovement(nx * speed, Math.max(0.15, Math.abs(velocity.y) * 0.3 + 0.1), nz * speed);
      // 把弹射物往外挪一点，避免下一 tick 又判定撞到同一个目标。
      projectile.setPos(projectile.getX() + nx * 0.6, projectile.getY() + 0.1, projectile.getZ() + nz * 0.6);

      if (target.level() instanceof ServerLevel serverLevel) {
         serverLevel.sendParticles(
            ParticleTypes.HAPPY_VILLAGER,
            projectile.getX(),
            projectile.getY(),
            projectile.getZ(),
            10,
            0.25,
            0.25,
            0.25,
            0.02
         );
         serverLevel.playSound(
            null,
            target.getX(),
            target.getY(),
            target.getZ(),
            SoundEvents.AMETHYST_BLOCK_CHIME,
            SoundSource.PLAYERS,
            1.0F,
            1.3F + target.getRandom().nextFloat() * 0.2F
         );
      }

      return true;
   }

   private static boolean tryDodgeFairyAttack(TamableFairyEntity fairy, DamageSource source) {
      if (fairy.hasEffect(MobEffectRegistry.EVASION.get()) && EvasionEffect.doEffect(fairy, source)) {
         return true;
      }

      return fairy.hasEffect(MobEffectRegistry.ABYSSAL_SHROUD.get()) && AbyssalShroudEffect.doEffect(fairy, source);
   }

   @SubscribeEvent
   public static void onLivingHurt(LivingHurtEvent event) {
      if (event.getEntity() instanceof EntityFairy wildFairy
         && !wildFairy.level().isClientSide
         && event.getSource().getEntity() instanceof Player attacker
         && (FairyPacifyGoal.isPacified(wildFairy) || isTamingItem(attacker.getMainHandItem()) || isTamingItem(attacker.getOffhandItem()))) {
         // 玩家主动打正在被安抚的野生妖精：记仇，让她还手
         FairyPacifyGoal.provoke(wildFairy, attacker);
      }

      if (!(event.getEntity() instanceof TamableFairyEntity fairy) || fairy.level().isClientSide) {
         return;
      }

      if (fairy instanceof CirnoEntity && isMaidFairyDamage(event.getSource())) {
         event.setAmount(event.getAmount() * CIRNO_FAIRY_DAMAGE_MULTIPLIER);
      }

      // 生命联结：和其他同主人、同样带有生命联结buff的女仆妖精平均分摊这次伤害。
      shareLifeLinkDamage(event, fairy);

      if (!fairy.isSinging() && !fairy.isFairySitting() && !FairySuppressionZone.suppresses(fairy)
         && event.getSource().getEntity() instanceof LivingEntity attacker) {
         fairy.respondToAttack(attacker);
      }
   }

   private static boolean isMaidFairyDamage(DamageSource source) {
      Entity attacker = source.getEntity();
      if (source.getDirectEntity() instanceof Projectile projectile && (attacker == null || attacker == projectile)) {
         attacker = projectile.getOwner();
      }
      return attacker instanceof EntityFairy || attacker instanceof TamableFairyEntity && !(attacker instanceof CirnoEntity);
   }

   /** 生命联结：把一只妖精受到的伤害平均分给同主人、同样带有该buff的其他女仆妖精。 */
   private static void shareLifeLinkDamage(LivingHurtEvent event, TamableFairyEntity fairy) {
      if (lifeLinkSharing) {
         return;
      }

      if (!fairy.isTame() || fairy.getOwnerUUID() == null || !fairy.hasEffect(FairySpellbook.LIFE_LINK_EFFECT.get())) {
         return;
      }

      if (!(fairy.level() instanceof ServerLevel serverLevel)) {
         return;
      }

      float amount = event.getAmount();
      if (amount <= 0.0F) {
         return;
      }

      UUID ownerId = fairy.getOwnerUUID();
      List<TamableFairyEntity> sharers = new ArrayList<>();

      for (TamableFairyEntity other : LOADED_FAIRIES.getOrDefault(serverLevel, Collections.emptySet())) {
         if (other != fairy && other.level() == serverLevel && serverLevel.getEntity(other.getId()) == other
            && other.isAlive()
            && other.isTame()
            && ownerId.equals(other.getOwnerUUID())
            && other.hasEffect(FairySpellbook.LIFE_LINK_EFFECT.get())) {
            sharers.add(other);
         }
      }

      if (sharers.isEmpty()) {
         return;
      }

      float share = amount / (float)(sharers.size() + 1);
      event.setAmount(share);

      lifeLinkSharing = true;
      try {
         for (TamableFairyEntity other : sharers) {
            if (!other.isAlive()) {
               continue;
            }

            other.invulnerableTime = 0;
            other.hurt(serverLevel.damageSources().magic(), share);
            serverLevel.sendParticles(
               ParticleTypes.HAPPY_VILLAGER,
               other.getX(),
               other.getY() + other.getBbHeight() * 0.6,
               other.getZ(),
               4,
               0.25,
               0.3,
               0.25,
               0.02
            );
         }
      } finally {
         lifeLinkSharing = false;
      }
   }

   @SubscribeEvent
   public static void onChangeTarget(LivingChangeTargetEvent event) {
      LivingEntity attacker = event.getEntity();
      LivingEntity newTarget = event.getNewTarget();
      if (newTarget != null) {
         // 正在唱「生灵颂歌」的女仆妖精：打断其他生物对她的仇恨。
         if (newTarget instanceof TamableFairyEntity singingFairy && singingFairy.isSinging()) {
            event.setNewTarget(null);
            event.setCanceled(true);
            return;
         }

         if (attacker instanceof EntityFairy wildFairy && !wildFairy.level().isClientSide) {
            boolean targetIsProvoker = newTarget instanceof Player player && FairyPacifyGoal.isProvoked(wildFairy, player);
            if (!targetIsProvoker && FairyPacifyGoal.isPacified(wildFairy)) {
               event.setNewTarget(null);
               event.setCanceled(true);
               return;
            }
         }

         if (attacker instanceof TamableFairyEntity fairy && fairy.isTame()) {
            if (FairyHelper.isAlly(fairy, newTarget)) {
               event.setNewTarget(null);
               event.setCanceled(true);
            }

            return;
         }

         // 无主（被解雇）的妖精也不把创造模式玩家当敌人。
         if (attacker instanceof TamableFairyEntity && !attacker.level().isClientSide
            && newTarget instanceof Player creative && creative.isCreative()) {
            event.setNewTarget(null);
            event.setCanceled(true);
            return;
         }

         if (newTarget instanceof TamableFairyEntity fairy && fairy.isTame()) {
            boolean friendlyAttacker = FairyHelper.isAlly(fairy, attacker) || attacker instanceof AbstractGolem && attacker.getLastHurtByMob() != fairy;
            if (friendlyAttacker) {
               event.setNewTarget(null);
               event.setCanceled(true);
            }
         }
      }
   }
}
