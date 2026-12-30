package cn.blockforge.generated.fairyspellbook.entity;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.ai.FairyFollowOwnerGoal;
import cn.blockforge.generated.fairyspellbook.ai.FairyOrbitGoal;
import cn.blockforge.generated.fairyspellbook.ai.FairySingGoal;
import cn.blockforge.generated.fairyspellbook.ai.FairyWanderGoal;
import cn.blockforge.generated.fairyspellbook.config.FairyConfig;
import cn.blockforge.generated.fairyspellbook.data.FairyAlliance;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyAdvancements;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.event.FairyBehaviour;
import cn.blockforge.generated.fairyspellbook.event.FairyEvents;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import cn.blockforge.generated.fairyspellbook.item.FairyDismissBookItem;
import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import cn.blockforge.generated.fairyspellbook.spell.FairyFeastSpell;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.EntityFairy;
import com.github.tartaricacid.touhoulittlemaid.entity.monster.FairyType;
import com.github.tartaricacid.touhoulittlemaid.entity.projectile.DanmakuShoot;
import com.github.tartaricacid.touhoulittlemaid.init.InitSounds;
import io.redspace.ironsspellbooks.capabilities.magic.SummonManager;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import io.redspace.ironsspellbooks.entity.mobs.frozen_humanoid.FrozenHumanoid;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class TamableFairyEntity extends TamableAnimal implements RangedAttackMob, FlyingAnimal {
   private static final ResourceLocation BABY_SPEED_ID = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "baby_speed");
   private static final AttributeModifier SPEED_MODIFIER_BABY = new AttributeModifier(
      BABY_SPEED_ID, 0.2, Operation.ADD_MULTIPLIED_BASE
   );
   private static final double AIMED_SHOT_PROBABILITY = 0.9;
   private static final String FAIRY_TYPE_TAG = "FairyType";
   private static final String BABY_TAG = "IsFairyBaby";
   private static final String STATE_TAG = "FairyState";
   /** 被雷电劈中增加最大生命上限的次数：每劈一次 +20，最多累计两次。 */
   private static final String LIGHTNING_STRIKES_TAG = "LightningStrikes";
   private static final String NEXT_LIGHTNING_BONUS_TICK_TAG = "NextLightningBonusTick";
   /** 仇恨记忆保留多少 tick（200 tick = 10 秒）：敌人隐身/被法术抹掉目标后在这段时间内找回来。 */
   private static final long AGGRO_MEMORY_TICKS = 200L;
   /** 目标超过这个距离（格）就算真的跟丢，不再保留仇恨。 */
   private static final double AGGRO_LEASH_DISTANCE = 48.0;
   private static final int MAX_LIGHTNING_STRIKES = 2;
   private static final double BASE_MAX_HEALTH = 20.0;
   private static final double LIGHTNING_HEALTH_BONUS = 20.0;
   private static final int LIGHTNING_STRIKE_COOLDOWN_TICKS = 60;
   public static final int CURTSY_DURATION_TICKS = 90;
   private static final EntityDataAccessor<Integer> DATA_FAIRY_TYPE = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Boolean> DATA_BABY_ID = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.BOOLEAN);
   private static final EntityDataAccessor<Byte> DATA_BEHAVIOUR = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.BYTE);
   private static final EntityDataAccessor<Boolean> DATA_COMBAT_LOCKED = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.BOOLEAN);
   /** 正在唱「生灵颂歌」时播放的动画编号：0 表示没在唱，1/2/3/4 对应 iss.singing1~4。 */
   private static final EntityDataAccessor<Integer> DATA_SINGING_ANIM = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.INT);
   private static final EntityDataAccessor<Long> DATA_CURTSY_END = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.LONG);
   private final FairyState fairyState = new FairyState();
   /** 法术召唤出来的妖精还剩多少 tick 就要消失。 */
   private int summonedTicksLeft;
   /** 被雷电劈中提升过最大生命上限的次数（0～2，存盘）。 */
   private int lightningStrikes;
   private long nextLightningBonusTick;
   /** 待机时随机转头/转身的目标角度和下一次换目标的时间（只在服务端用，不存盘）。 */
   private float idleLookTargetYaw;
   private float idleLookTargetPitch;
   private int idleLookNextChangeTick;
   private boolean idleLookTargetSet;

   public TamableFairyEntity(EntityType<? extends TamableAnimal> entityType, Level level) {
      super(entityType, level);
      this.moveControl = new FlyingMoveControl(this, 15, true);
      this.setPersistenceRequired();
   }

   public static Builder createAttributes() {
      return Mob.createMobAttributes()
         .add(Attributes.MAX_HEALTH, BASE_MAX_HEALTH)
         .add(Attributes.FOLLOW_RANGE, 35.0)
         .add(Attributes.MOVEMENT_SPEED, 0.25)
         .add(Attributes.ATTACK_DAMAGE, 1.5)
         .add(Attributes.ARMOR, 1.0)
         .add(Attributes.FLYING_SPEED, 0.4);
   }

   @Nullable
   public static TamableFairyEntity convertFromWild(EntityFairy wild, Player owner, ServerLevel level) {
      TamableFairyEntity fairy = (TamableFairyEntity)((EntityType)FairySpellbook.TAMABLE_FAIRY.get()).create(level);
      if (fairy == null) {
         return null;
      } else {
         fairy.moveTo(wild.getX(), wild.getY(), wild.getZ(), wild.getYRot(), wild.getXRot());
         fairy.setYHeadRot(wild.getYHeadRot());
         fairy.yBodyRot = wild.yBodyRot;
         fairy.setFairyTypeOrdinal(wild.getFairyTypeOrdinal());
         fairy.setBaby(wild.isBaby());
         if (wild.hasCustomName()) {
            fairy.setCustomName(wild.getCustomName());
         }

         fairy.tame(owner);
         fairy.setBehaviour(0);
         fairy.getFairyState().setWanderRadius((Integer)FairyConfig.DEFAULT_WANDER_RADIUS.get());
         fairy.setPersistenceRequired();
         fairy.setNoGravity(true);
         float healthRatio = wild.getMaxHealth() > 0.0F ? wild.getHealth() / wild.getMaxHealth() : 1.0F;
         fairy.setHealth(Math.max(1.0F, Math.min(fairy.getMaxHealth(), fairy.getMaxHealth() * healthRatio)));
         fairy.startCurtsy(owner);
         if (!level.addFreshEntity(fairy)) {
            return null;
         }
         wild.discard();
         return fairy;
      }
   }

   protected void registerGoals() {
      // 唱歌时由专门的歌唱目标接管移动：围着主人保持至少 7 格、面向主人、彼此至少隔 0.5 格。
      this.goalSelector.addGoal(0, new FairySingGoal(this));
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(1, new FairyOrbitGoal(this));
      this.goalSelector.addGoal(2, new FairyFollowOwnerGoal(this));
      this.goalSelector.addGoal(3, new FairyWanderGoal(this));
      this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F) {
         public boolean canUse() {
            return TamableFairyEntity.this.getTarget() == null && !TamableFairyEntity.this.isSinging() && super.canUse();
         }

         public boolean canContinueToUse() {
            return TamableFairyEntity.this.getTarget() == null && !TamableFairyEntity.this.isSinging() && super.canContinueToUse();
         }
      });
      this.goalSelector.addGoal(5, new RandomLookAroundGoal(this) {
         public boolean canUse() {
            return TamableFairyEntity.this.getTarget() == null && !TamableFairyEntity.this.isSinging() && super.canUse();
         }

         public boolean canContinueToUse() {
            return TamableFairyEntity.this.getTarget() == null && !TamableFairyEntity.this.isSinging() && super.canContinueToUse();
         }
      });
   }

   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(DATA_FAIRY_TYPE, FairyType.BLACK.ordinal());
      builder.define(DATA_BABY_ID, false);
      builder.define(DATA_BEHAVIOUR, (byte)0);
      builder.define(DATA_COMBAT_LOCKED, false);
      builder.define(DATA_SINGING_ANIM, 0);
      builder.define(DATA_CURTSY_END, 0L);
      builder.define(DATA_CAST, new CompoundTag());
   }

   // 同步一次完整的施法事件，避免瞬发法术在同一 tick 开始和结束时丢失动作。
   private static final EntityDataAccessor<CompoundTag> DATA_CAST = SynchedEntityData.defineId(TamableFairyEntity.class, EntityDataSerializers.COMPOUND_TAG);

   public void showCast(String spellId, boolean finish, boolean timed) {
      CompoundTag event = new CompoundTag();
      event.putString("Spell", spellId);
      event.putBoolean("Finish", finish);
      event.putBoolean("Timed", timed);
      event.putLong("Start", this.level().getGameTime());
      this.entityData.set(DATA_CAST, event);
   }

   public void showCastClip(String clip) {
      CompoundTag event = new CompoundTag();
      event.putString("Clip", clip);
      event.putLong("Start", this.level().getGameTime());
      this.entityData.set(DATA_CAST, event);
   }

   public void stopCastAnimation() {
      this.entityData.set(DATA_CAST, new CompoundTag());
   }

   public CompoundTag getCastAnimation() {
      return this.entityData.get(DATA_CAST);
   }

   public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
      if (DATA_BABY_ID.equals(key)) {
         this.refreshDimensions();
      }

      super.onSyncedDataUpdated(key);
   }

   protected PathNavigation createNavigation(Level level) {
      FlyingPathNavigation navigator = new FlyingPathNavigation(this, level);
      navigator.setCanOpenDoors(false);
      navigator.setCanFloat(true);
      navigator.setCanPassDoors(true);
      return navigator;
   }

   public void tick() {
      boolean curtsying = this.isCurtsying();
      if (curtsying) {
         this.setDeltaMovement(Vec3.ZERO);
      }
      super.tick();
      if (curtsying) {
         this.setDeltaMovement(Vec3.ZERO);
         if (this.level() instanceof ServerLevel && this.getOwner() instanceof Player player) {
            this.faceCurtsyPlayer(player);
         }
         return;
      }

      if (this.level() instanceof ServerLevel serverLevel) {
         if (this.isSummonedFairy() && !this.tickSummoned(serverLevel)) {
            return;
         }

         FairyBehaviour.tick(this, serverLevel);
      }

      if (this.isCombatLocked()) {
         float yaw = this.getYRot();
         this.yBodyRot = yaw;
         this.yBodyRotO = this.yRotO;
      }
   }

   private void startCurtsy(Player player) {
      this.getNavigation().stop();
      this.setDeltaMovement(Vec3.ZERO);
      this.faceCurtsyPlayer(player);
      this.entityData.set(DATA_CURTSY_END, this.level().getGameTime() + CURTSY_DURATION_TICKS);
   }

   private void faceCurtsyPlayer(Player player) {
      double dx = player.getX() - this.getX();
      double dz = player.getZ() - this.getZ();
      if (dx * dx + dz * dz < 0.0001) {
         return;
      }
      float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
      this.setYRot(yaw);
      this.yBodyRot = yaw;
      this.setYHeadRot(yaw);
   }

   public long getCurtsyTicksLeft() {
      return Math.max(0L, this.entityData.get(DATA_CURTSY_END) - this.level().getGameTime());
   }

   public boolean isCurtsying() {
      return this.getCurtsyTicksLeft() > 0L;
   }

   @Override
   public boolean isEffectiveAi() {
      return super.isEffectiveAi() && !this.isCurtsying();
   }

   @Override
   public void move(MoverType type, Vec3 movement) {
      if (!this.isCurtsying()) {
         super.move(type, movement);
      }
   }

   /** 法术召唤出来的妖精：倒计时到了就消失，平时身上冒一点紫色粒子。返回 false 表示这只妖精已经被移除。 */
   private boolean tickSummoned(ServerLevel level) {
      if (this.summonedTicksLeft > 0) {
         this.summonedTicksLeft--;
         if (this.summonedTicksLeft <= 0) {
            this.discard();
            return false;
         }
      } else {
         this.discard();
         return false;
      }

      if ((this.tickCount + this.getId()) % 6 == 0) {
         level.sendParticles(
            this.getSummonParticle(),
            this.getX() + (this.random.nextDouble() - 0.5) * 0.5,
            this.getY() + 0.4 + this.random.nextDouble() * 0.8,
            this.getZ() + (this.random.nextDouble() - 0.5) * 0.5,
            1,
            0.0,
            0.0,
            0.0,
            0.01
         );
      }

      return true;
   }

   protected SimpleParticleType getSummonParticle() {
      return ParticleTypes.PORTAL;
   }

   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      // 用法术召唤出来的妖精不能交互：不能开界面、不能喂食、不能收进妖精之匣、也不能被解雇。
      if (this.isSummonedFairy()) {
         return InteractionResult.PASS;
      }

      if (this.isCurtsying()) {
         return InteractionResult.sidedSuccess(this.level().isClientSide);
      }

      ItemStack held = player.getItemInHand(hand);
      if (held.is(Items.NAME_TAG) || held.is(Items.LEAD)) {
         return InteractionResult.PASS;
      } else if (held.getItem() instanceof FairyDismissBookItem) {
         if (!this.level().isClientSide) {
            if (this.isTame()) {
               if (!FairyHelper.isOwner(this, player)) {
                  player.displayClientMessage(
                     Component.translatable("message.fairy_spellbook.dismiss_not_owner").withStyle(ChatFormatting.RED), true
                  );
                  return InteractionResult.CONSUME;
               }

               this.dismissFairy();
               if (this.level() instanceof ServerLevel serverLevel) {
                  serverLevel.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.7, this.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
               }

               SoundEvent dismissSound = this.getDismissSound();
               if (dismissSound != null) {
                  this.playSound(dismissSound, 1.0F, 0.9F + this.getRandom().nextFloat() * 0.1F);
               }
               player.displayClientMessage(
                  Component.translatable("message.fairy_spellbook.dismissed", this.getDisplayName()).withStyle(ChatFormatting.GOLD), true
               );
            }
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (held.getItem() instanceof FairyBoxItem) {
         if (!this.level().isClientSide) {
            if (!this.canStoreInFairyBox() || this.isPassenger() || this.isVehicle()) {
               player.displayClientMessage(Component.translatable("message.fairy_spellbook.box_cannot_store").withStyle(ChatFormatting.RED), true);
            } else if (!this.isTame()) {
               // 无主的妖精不能被收进匣子，只有这时候才给提示。
               player.displayClientMessage(Component.translatable("message.fairy_spellbook.box_ownerless").withStyle(ChatFormatting.RED), true);
            } else if (!FairyHelper.isOwner(this, player)) {
               player.displayClientMessage(Component.translatable("message.fairy_spellbook.not_owner").withStyle(ChatFormatting.RED), true);
            } else if (FairyBoxData.isFull(held)) {
               player.displayClientMessage(Component.translatable("message.fairy_spellbook.box_full").withStyle(ChatFormatting.RED), true);
            } else {
               FairyState state = this.getFairyState();
               long now = this.level().getGameTime();
               FairySpellCaster.interruptContinuousCast(this, state, now);
               FairySpellCaster.interruptMultiCast(this, state, now);
               // 收进妖精之匣时，把这只妖精用法术召唤出来的召唤物一并收回。
               if (this.level() instanceof ServerLevel serverLevel) {
                  FairySpellCaster.recallSummons(this, state, serverLevel, now);
               }

               if (FairyBoxData.storeFairy(held, this, now)) {
                  FairyBoxData.syncHeld(player, held, hand);
                  // 和魂符收女仆一样的水花音效。
                  this.playSound(SoundEvents.PLAYER_SPLASH, 1.0F, 0.9F + this.getRandom().nextFloat() * 0.1F);
                  if (this.level() instanceof ServerLevel serverLevel) {
                     serverLevel.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 0.7, this.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
                  }

                  player.displayClientMessage(
                     Component.translatable("message.fairy_spellbook.box_stored", this.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE),
                     true
                  );
                  this.discard();
               } else {
                  player.displayClientMessage(Component.translatable("message.fairy_spellbook.box_cannot_store").withStyle(ChatFormatting.RED), true);
               }
            }
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (!this.isTame()) {
         // 被解雇（无主）的妖精：拿驯服物品右键可以重新驯服，其他互动都不弹提示文字。
         if (this.isTamingItemFor(held)) {
            if (!this.level().isClientSide) {
               this.tryRetame(player, held);
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
         }

         return hand == InteractionHand.MAIN_HAND ? InteractionResult.sidedSuccess(this.level().isClientSide) : InteractionResult.PASS;
      } else if (!FairyHelper.isOwner(this, player)) {
         if (!this.level().isClientSide && hand == InteractionHand.MAIN_HAND) {
            player.displayClientMessage(Component.translatable("message.fairy_spellbook.not_owner").withStyle(ChatFormatting.RED), true);
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (this.isTamingItemFor(held) && this.getHealth() < this.getMaxHealth()) {
         if (!this.level().isClientSide) {
            this.healByHand(player, held);
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      } else if (hand != InteractionHand.MAIN_HAND) {
         return InteractionResult.PASS;
      } else {
         if (!this.level().isClientSide) {
            if (player.isShiftKeyDown()) {
               this.cycleBehaviour(player);
            } else if (this.canOpenFairyScreen()) {
               this.openSpellScreen(player);
            }
         }

         return InteractionResult.sidedSuccess(this.level().isClientSide);
      }
   }

   /** 用妖精解雇书把这只妖精变成无主状态：装备、法术和设置都保留，只是不再有主人。 */
   public void dismissFairy() {
      FairyState state = this.getFairyState();
      long now = this.level().getGameTime();
      FairySpellCaster.interruptContinuousCast(this, state, now);
      FairySpellCaster.interruptMultiCast(this, state, now);
      if (this.level() instanceof ServerLevel serverLevel) {
         FairySpellCaster.recallSummons(this, state, serverLevel, now);
      }

      this.clearTarget();
      state.clearAggroTarget();
      this.setTame(false, false);
      this.setOwnerUUID(null);
      // 无主以后改成游荡，活动范围设在她现在的位置；其余设置原样保留
      this.setBehaviour(FairyState.BEHAVIOUR_WANDER);
      this.fairyState.setWanderCenter(this.getX(), this.getY(), this.getZ());
      this.setOrderedToSit(false);
      this.setNoAi(false);
      this.setNoGravity(true);
      this.setCombatLocked(false);
      state.setStance(0, 0L);
      this.setPersistenceRequired();
   }

   /** 用驯服物品把无主（被解雇）的妖精重新驯服回自己名下，成功后改成跟随。 */
   private void tryRetame(Player player, ItemStack held) {
      if (this.level() instanceof ServerLevel serverLevel && this.isAlive()) {
         if (!player.getAbilities().instabuild) {
            held.shrink(1);
         }

         double chance = (Double)FairyConfig.TAME_CHANCE.get();
         if (serverLevel.getRandom().nextDouble() >= chance) {
            serverLevel.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.7, this.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
            return;
         }

         FairyState state = this.getFairyState();
         long now = serverLevel.getGameTime();
         FairySpellCaster.interruptContinuousCast(this, state, now);
         FairySpellCaster.interruptMultiCast(this, state, now);
         this.tame(player);
         this.setBehaviour(FairyState.BEHAVIOUR_FOLLOW);
         this.setOrderedToSit(false);
         this.setNoAi(false);
         this.setNoGravity(true);
         this.clearTarget();
         this.setCombatLocked(false);
         state.setStance(0, 0L);
         this.setPersistenceRequired();
         this.startCurtsy(player);
         serverLevel.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.7, this.getZ(), 8, 0.4, 0.4, 0.4, 0.02);
         FairyAdvancements.award(player, FairyAdvancements.FAIRY_CONTRACT);
         player.displayClientMessage(this.getTamingSuccessMessage().withStyle(ChatFormatting.LIGHT_PURPLE), true);
      }
   }

   protected MutableComponent getTamingSuccessMessage() {
      return Component.translatable("message.fairy_spellbook.tamed");
   }

   private void healByHand(Player player, ItemStack held) {
      int amount = (Integer)FairyConfig.HEAL_AMOUNT.get();
      if (!player.getAbilities().instabuild) {
         held.shrink(1);
      }

      float before = this.getHealth();
      this.heal((float)amount);
      int healed = Math.round(this.getHealth() - before);
      if (this.level() instanceof ServerLevel serverLevel) {
         serverLevel.sendParticles(ParticleTypes.HEART, this.getX(), this.getY() + 0.8, this.getZ(), 6, 0.35, 0.35, 0.35, 0.02);
      }

      player.displayClientMessage(Component.translatable("message.fairy_spellbook.healed", new Object[]{healed}).withStyle(ChatFormatting.LIGHT_PURPLE), true);
   }

   protected final void cycleBehaviour(Player player) {
      int next = this.fairyState.nextBehaviour();
      this.setBehaviour(next);
      if (next == 1) {
         FairySpellCaster.interruptContinuousCast(this, this.fairyState, this.level().getGameTime());
         FairySpellCaster.interruptMultiCast(this, this.fairyState, this.level().getGameTime());
         this.setNoAi(true);
         this.setNoGravity(false);
         this.getNavigation().stop();
         this.clearTarget();
         this.fairyState.clearAggroTarget();
         this.setCombatLocked(false);
         this.setDeltaMovement(0.0, 0.0, 0.0);
      } else {
         this.setNoAi(false);
         this.setNoGravity(true);
         if (next == 2) {
            this.fairyState.setWanderCenter(this.getX(), this.getY(), this.getZ());
            this.getNavigation().stop();
         }
      }

      player.displayClientMessage(Component.translatable(behaviourMessageKey(next)).withStyle(ChatFormatting.LIGHT_PURPLE), true);
   }

   private static String behaviourMessageKey(int behaviour) {
      return switch (behaviour) {
         case 1 -> "message.fairy_spellbook.sitting";
         case 2 -> "message.fairy_spellbook.wandering";
         default -> "message.fairy_spellbook.following";
      };
   }

   private void openSpellScreen(Player player) {
      if (player instanceof ServerPlayer serverPlayer) {
         serverPlayer.openMenu(
            new SimpleMenuProvider((windowId, inventory, p) -> new FairySpellMenu(windowId, inventory, this), this.getDisplayName()), buffer -> {
               buffer.writeVarInt(this.getId());

               for (int slot = 0; slot < 6; slot++) {
                  buffer.writeByte(this.fairyState.getSlotMode(slot));
               }

               buffer.writeVarInt(this.fairyState.getWanderRadius());
               buffer.writeByte(this.fairyState.isAutoAttackEnabled() ? 1 : 0);
               buffer.writeByte(this.fairyState.isBarrageAttackEnabled() ? 1 : 0);
               buffer.writeUtf(FairySpellMenu.nameFromState(this), 32);
            }
         );
      }
   }

   public void performRangedAttack(LivingEntity target, float distanceFactor) {
      // 弹幕攻击被关掉的妖精（比如琪露诺）不发射弹幕。
      if (!this.canUseBarrageAttack()) {
         return;
      }

      float damageBase = 1.0F;
      Difficulty difficulty = target.level().getDifficulty();
      switch (difficulty) {
         case NORMAL:
            damageBase = 1.5F;
            break;
         case HARD:
            damageBase = 2.0F;
      }

      if ((double)this.random.nextFloat() <= 0.9) {
         DanmakuShoot.create()
            .setWorld(this.level())
            .setThrower(this)
            .setTarget(target)
            .setRandomColor()
            .setRandomType()
            .setDamage(distanceFactor + damageBase)
            .setGravity(0.0F)
            .setVelocity(0.2F * (distanceFactor + 1.0F))
            .setInaccuracy(0.2F)
            .aimedShot();
      } else {
         DanmakuShoot.create()
            .setWorld(this.level())
            .setThrower(this)
            .setTarget(target)
            .setRandomColor()
            .setRandomType()
            .setDamage(distanceFactor + damageBase + 0.5F)
            .setGravity(0.0F)
            .setVelocity(0.2F * (distanceFactor + 1.0F))
            .setInaccuracy(0.2F)
            .setFanNum(3)
            .setYawTotal(Math.PI / 6)
            .fanShapedShot();
      }
   }

   /**
    * 这只妖精会不会发射弹幕。琪露诺等特殊妖精覆写成 false，只靠法术战斗；
    * 覆写成 false 时，没打开界面的妖精也不会发射弹幕。
    */
   public boolean canUseBarrageAttack() {
      return true;
   }

   /**
    * 敌人用霜步留下的冰雕分身、霜冻死亡留下的冰雕只是替身，不是真正要打的敌人。
    * 拦截这类替身，妖精就不会被它把仇恨顶掉。
    */
   private static boolean isDecoyTarget(@Nullable LivingEntity target) {
      return target instanceof FrozenHumanoid;
   }

   /**
    * 防止仇恨被外部原因弄丢：
    * <ul>
    *   <li>霜步留下的冰雕替身会嘲讽周围的怪，这里直接无视它；</li>
    *   <li>隐身术之类的法术会遍历附近的怪物把目标清成 null，这里在旧目标还活着、没跑远、也不是盟友时保留原来的仇恨。</li>
    * </ul>
    * 妖精自己主动放下仇恨的地方一律改调 {@link #clearTarget()}。
    */
   @Override
   public void setTarget(@Nullable LivingEntity target) {
      if (target != null && !FairyHelper.isAttackableTarget(target)) {
         return;
      }

      if (target != null && target != this && isDecoyTarget(target)) {
         return;
      }

      if (target == null) {
         LivingEntity current = super.getTarget();
         if (current != null && shouldKeepTargetOnExternalClear(current)) {
            return;
         }
      }

      super.setTarget(target);
      if (this.fairyState != null) {
         if (target == null) {
            this.fairyState.clearAggroTarget();
         } else {
            this.rememberAggroTarget(target);
         }
      }
   }

   /** 妖精自己主动放下仇恨（坐下、被压制、传送、解雇等）时用这个，不受上面的防丢保护拦截。 */
   public void clearTarget() {
      this.fairyState.clearAggroTarget();
      super.setTarget(null);
   }

   private boolean shouldKeepTargetOnExternalClear(LivingEntity current) {
      return current != this
         && FairyHelper.isAttackableTarget(current)
         && !FairyHelper.isAlly(this, current)
         && (double)this.distanceTo(current) <= AGGRO_LEASH_DISTANCE;
   }

   /** 把当前目标记进仇恨记忆，并把保留时间刷新到 10 秒后。 */
   public void rememberAggroTarget(LivingEntity target) {
      if (this.fairyState == null || this.level() == null || this.level().isClientSide) {
         return;
      }

      this.fairyState.rememberAggroTarget(target.getUUID(), this.level().getGameTime() + AGGRO_MEMORY_TICKS);
   }

   /**
    * 目标被隐身术之类的法术从外部抹掉（或者因为区块卸载等原因丢了引用）以后，
    * 从仇恨记忆里按 UUID 把还在打的敌人找回来。
    */
   @Nullable
   public LivingEntity restoreAggroTarget() {
      if (!(this.level() instanceof ServerLevel serverLevel)) {
         return null;
      }

      UUID uuid = this.fairyState.getAggroTargetUuid();
      long until = this.fairyState.getAggroTargetUntil();
      if (uuid == null || serverLevel.getGameTime() > until) {
         this.fairyState.clearAggroTarget();
         return null;
      }

      Entity entity = serverLevel.getEntity(uuid);
      if (!(entity instanceof LivingEntity living)) {
         return null;
      }

      if (isDecoyTarget(living)
         || !FairyHelper.isAttackableTarget(living)
         || living == this
         || FairyHelper.isAlly(this, living)
         || (double)this.distanceTo(living) > AGGRO_LEASH_DISTANCE) {
         this.fairyState.clearAggroTarget();
         return null;
      }

      super.setTarget(living);
      this.rememberAggroTarget(living);
      return living;
   }

   public boolean isAlliedTo(Entity other) {
      if (other == null) {
         return false;
      } else if (other == this) {
         return true;
      } else {
         return FairyAlliance.areFriendly(this, other) ? true : super.isAlliedTo(other);
      }
   }

   public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
      return !FairyHelper.isAlly(this, target);
   }

   public boolean causeFallDamage(float distance, float damageMultiplier, DamageSource source) {
      return false;
   }

   /**
    * 像车万女仆一样，被雷劈中会提升最大生命上限：每劈一次 +20 点，最多提升两次（共 +40，最大生命 60）。
    * 只有驯服后的女仆妖精才会获得这个效果，法术召唤出来的妖精不算。
    */
   @Override
   public void thunderHit(ServerLevel level, LightningBolt lightningBolt) {
      super.thunderHit(level, lightningBolt);
      if (this.isSummonedFairy() || !this.isTame()) {
         return;
      }

      if (this.lightningStrikes >= MAX_LIGHTNING_STRIKES) {
         return;
      }

      long now = level.getGameTime();
      if (now < this.nextLightningBonusTick) {
         return;
      }

      this.nextLightningBonusTick = now + LIGHTNING_STRIKE_COOLDOWN_TICKS;
      this.lightningStrikes++;
      AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
      if (maxHealth != null) {
         maxHealth.setBaseValue(this.getFairyBaseMaxHealth() + LIGHTNING_HEALTH_BONUS * this.lightningStrikes);
      }
   }

   /** 在伤害通过盾牌与无敌帧判定后、护甲计算前分摊生命联结伤害。 */
   @Override
   protected void actuallyHurt(DamageSource source, float amount) {
      if (!this.isInvulnerableTo(source) && !this.damageContainers.isEmpty()) {
         var damage = this.damageContainers.peek();
         FairyEvents.onFairyHurt(this, damage);
         amount = damage.getNewDamage();
      }
      super.actuallyHurt(source, amount);
   }

   /** 驯服后的女仆妖精不会被淹死（无主的妖精还是会溺水）。 */
   @Override
   protected int decreaseAirSupply(int air) {
      return this.isTame() ? air : super.decreaseAirSupply(air);
   }

   public boolean isFlying() {
      return !this.onGround();
   }

   public boolean isBaby() {
      return (Boolean)this.entityData.get(DATA_BABY_ID);
   }

   public void setBaby(boolean isBaby) {
      this.entityData.set(DATA_BABY_ID, isBaby);
      if (!this.level().isClientSide) {
         AttributeInstance attribute = this.getAttribute(Attributes.FLYING_SPEED);
         if (attribute != null) {
            attribute.removeModifier(SPEED_MODIFIER_BABY);
            if (isBaby) {
               attribute.addTransientModifier(SPEED_MODIFIER_BABY);
            }
         }
      }
   }

   public float getScale() {
      return this.isBaby() ? 0.75F : 1.0F;
   }

   @Override
   protected EntityDimensions getDefaultDimensions(Pose pose) {
      EntityDimensions dimensions = super.getDefaultDimensions(pose);
      return this.isBaby() ? dimensions.withEyeHeight(dimensions.eyeHeight() - 0.1F) : dimensions;
   }

   public boolean isFood(ItemStack stack) {
      return false;
   }

   @Nullable
   public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
      return null;
   }

   public boolean removeWhenFarAway(double distanceToClosestPlayer) {
      return false;
   }

   /** 驯服这只妖精用的物品；琪露诺会覆盖成蛋糕和曲奇。 */
   public boolean isTamingItemFor(ItemStack stack) {
      return FairyEvents.isTamingItem(stack);
   }

   public boolean isTemptingItemFor(ItemStack stack) {
      return this.isTamingItemFor(stack);
   }

   /** 能不能右键打开她的法术与装备界面；琪露诺没有界面。 */
   protected boolean canOpenFairyScreen() {
      return true;
   }

   /** 能不能收进妖精之匣；琪露诺不能收进匣子。 */
   protected boolean canStoreInFairyBox() {
      return true;
   }

   /** 会不会被「生灵颂歌」选去一起歌唱；琪露诺不会参与歌唱。 */
   public boolean canJoinLivingSong() {
      return true;
   }

   /** 是否使用固定技能组（死亡时不掉落、读档时由实体自己重建）。 */
   public boolean hasFixedSpellLoadout() {
      return false;
   }

   public int getSpellCastIntervalTicks() {
      return FairyConfig.CAST_INTERVAL_TICKS.get();
   }

   public double getSpellCooldownMultiplier() {
      return 1.0;
   }

   public boolean skipsSpellChant(boolean combatSlot, int slotMode) {
      return false;
   }

   /** 跟随模式下的飞行速度倍率，所有妖精都是 1.0（琪露诺和女仆妖精一致）。 */
   public double getFollowFlightSpeedMultiplier() {
      return 1.0;
   }

   /**
    * 特殊妖精覆写：某个法术专属的连发设置，返回 {最少段数, 最多段数, 每段间隔 tick}。
    * 返回 null 表示沿用法术自身的重施次数和默认段间隔。
    */
   @Nullable
   public int[] getCustomMultiCastConfig(@Nullable String spellId, int spellLevel) {
      return null;
   }

   /** 被雷劈提升生命上限时的基础最大生命值；琪露诺的基础值是 60。 */
   protected double getFairyBaseMaxHealth() {
      return BASE_MAX_HEALTH;
   }

   public FairyState getFairyState() {
      return this.fairyState;
   }

   public int getFairyTypeOrdinal() {
      return (Integer)this.entityData.get(DATA_FAIRY_TYPE);
   }

   public void setFairyTypeOrdinal(int ordinal) {
      int count = FairyType.values().length;
      int normalized = count > 0 ? Math.floorMod(ordinal, count) : 0;
      this.entityData.set(DATA_FAIRY_TYPE, normalized);
   }

   public int getBehaviour() {
      return (Byte)this.entityData.get(DATA_BEHAVIOUR);
   }

   public void setBehaviour(int behaviour) {
      this.fairyState.setBehaviour(behaviour);
      int normalized = this.fairyState.getBehaviour();
      this.entityData.set(DATA_BEHAVIOUR, (byte)normalized);
      this.setOrderedToSit(normalized == 1);
   }

   public boolean isFairySitting() {
      return this.getBehaviour() == 1;
   }

   public boolean isFairyWandering() {
      return this.getBehaviour() == 2;
   }

   public boolean isCombatLocked() {
      return (Boolean)this.entityData.get(DATA_COMBAT_LOCKED);
   }

   public void setCombatLocked(boolean locked) {
      if ((Boolean)this.entityData.get(DATA_COMBAT_LOCKED) != locked) {
         this.entityData.set(DATA_COMBAT_LOCKED, locked);
      }
   }

   /** 客户端生成和读取存档都按实体类型判断，不再单独同步可变标志。 */
   public final boolean isSummonedFairy() {
      return this instanceof IMagicSummon;
   }

   /** 正在唱「生灵颂歌」时返回 1/2/3/4（播放哪段歌唱动画），没在唱返回 0。 */
   public int getSingingAnim() {
      return (Integer)this.entityData.get(DATA_SINGING_ANIM);
   }

   public void setSingingAnim(int anim) {
      int normalized = anim <= 0 ? 0 : Math.floorMod(anim - 1, 4) + 1;
      this.entityData.set(DATA_SINGING_ANIM, normalized);
   }

   public boolean isSinging() {
      return this.getSingingAnim() > 0;
   }

   /** 待机时的随机视线目标：偏航角、俯仰角（度）。 */
   public float getIdleLookTargetYaw() {
      return this.idleLookTargetYaw;
   }

   public float getIdleLookTargetPitch() {
      return this.idleLookTargetPitch;
   }

   public void setIdleLookTarget(float yaw, float pitch) {
      this.idleLookTargetYaw = yaw;
      this.idleLookTargetPitch = pitch;
      this.idleLookTargetSet = true;
   }

   public boolean hasIdleLookTarget() {
      return this.idleLookTargetSet;
   }

   public int getIdleLookNextChangeTick() {
      return this.idleLookNextChangeTick;
   }

   public void setIdleLookNextChangeTick(int tick) {
      this.idleLookNextChangeTick = tick;
   }

   public int getRemainingSummonTicks() {
      return this.summonedTicksLeft;
   }

   public void setRemainingSummonTicks(int ticks) {
      this.summonedTicksLeft = Math.max(0, ticks);
   }

   public void addAdditionalSaveData(CompoundTag compound) {
      super.addAdditionalSaveData(compound);
      compound.putInt("FairyType", this.getFairyTypeOrdinal());
      compound.putBoolean("IsFairyBaby", this.isBaby());
      if (this.isSummonedFairy()) compound.putInt("SummonedTicksLeft", this.summonedTicksLeft);
      compound.putInt(LIGHTNING_STRIKES_TAG, this.lightningStrikes);
      compound.putLong(NEXT_LIGHTNING_BONUS_TICK_TAG, this.nextLightningBonusTick);
      compound.put("FairyState", this.fairyState.saveToTag(this.registryAccess()));
   }

   public void readAdditionalSaveData(CompoundTag compound) {
      super.readAdditionalSaveData(compound);
      if (compound.contains("FairyType", 3)) {
         this.setFairyTypeOrdinal(compound.getInt("FairyType"));
      }

      if (compound.contains("IsFairyBaby", 1)) {
         this.setBaby(compound.getBoolean("IsFairyBaby"));
      }

      if (this.isSummonedFairy()) {
         this.summonedTicksLeft = compound.contains("SummonedTicksLeft", 3)
            ? compound.getInt("SummonedTicksLeft")
            : FairyFeastSpell.DURATION_TICKS;
      }

      this.lightningStrikes = Math.max(0, Math.min(MAX_LIGHTNING_STRIKES, compound.getInt(LIGHTNING_STRIKES_TAG)));
      this.nextLightningBonusTick = compound.getLong(NEXT_LIGHTNING_BONUS_TICK_TAG);
      // 按雷击次数重算基础生命上限，避免重复叠加加成。
      AttributeInstance maxHealth = this.getAttribute(Attributes.MAX_HEALTH);
      if (maxHealth != null) {
         maxHealth.setBaseValue(this.getFairyBaseMaxHealth() + LIGHTNING_HEALTH_BONUS * this.lightningStrikes);
      }

      if (compound.contains("FairyState", 10)) {
         this.fairyState.loadFromTag(compound.getCompound("FairyState"), this.registryAccess());
      }

      this.setBehaviour(this.fairyState.getBehaviour());
      if (this.isFairyWandering() && !this.fairyState.hasWanderCenter()) {
         // 结构模板载入时，原版已把实体位置转换成新世界中的落点。
         this.fairyState.setWanderCenter(this.getX(), this.getY(), this.getZ());
      }
      this.setPersistenceRequired();
   }

   /** 法术召唤的妖精消失时（时间到或被收回）冒一阵粒子、放个音效；唱歌期间只冒粒子不出声。 */
   public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
      if (!this.level().isClientSide && this.isSummonedFairy() && reason.shouldDestroy()) {
         // 召回和自然到期都可能直接 discard，不经过死亡事件。卸载区块不清除归属。
         SummonManager.removeSummon(this);
         SummonManager.stopTrackingExpiration(this);
         if (this.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(
               ParticleTypes.PORTAL, this.getX(), this.getY() + 0.8, this.getZ(), 16, 0.3, 0.4, 0.3, 0.04
            );
            SoundEvent ambientSound = this.getAmbientSound();
            if (ambientSound != null) {
               serverLevel.playSound(
                  null,
                  this.getX(),
                  this.getY(),
                  this.getZ(),
                  ambientSound,
                  net.minecraft.sounds.SoundSource.NEUTRAL,
                  1.0F,
                  1.25F
               );
            }
         }
      }

      super.remove(reason);
   }

   /**
    * 正在唱「生灵颂歌」时完全静音：受击、死亡、日常随机叫唤，以及解雇/收起等操作音效都不发出，
    * 只留客户端播放的颂歌音乐。歌唱状态走同步数据，单机和联机两端都会生效。
    */
   @Override
   public void playSound(SoundEvent sound, float volume, float pitch) {
      if (this.isSinging()) {
         return;
      }

      super.playSound(sound, volume, pitch);
   }

   @Nullable
   protected SoundEvent getAmbientSound() {
      return this.isSinging() ? null : (SoundEvent)InitSounds.FAIRY_AMBIENT.get();
   }

   @Nullable
   protected SoundEvent getDismissSound() {
      return InitSounds.FAIRY_HURT.get();
   }

   protected SoundEvent getHurtSound(DamageSource damageSource) {
      return this.isSinging() ? null : (SoundEvent)InitSounds.FAIRY_HURT.get();
   }

   protected SoundEvent getDeathSound() {
      return this.isSinging() ? null : (SoundEvent)InitSounds.FAIRY_DEATH.get();
   }
}
