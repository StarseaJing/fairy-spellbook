package cn.blockforge.generated.fairyspellbook.entity;

import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public abstract class SpecialFairyEntity extends TamableFairyEntity {
   private static final double BASE_HEALTH = 120.0;

   protected SpecialFairyEntity(EntityType<? extends TamableAnimal> type, Level level) {
      super(type, level);
   }

   public static AttributeSupplier.Builder createAttributes() {
      return TamableFairyEntity.createAttributes()
         .add(Attributes.MAX_HEALTH, BASE_HEALTH)
         .add(Attributes.ARMOR, 20.0);
   }

   @Override
   protected double getFairyBaseMaxHealth() {
      return BASE_HEALTH;
   }

   @Override
   public int getSpellCastIntervalTicks() {
      return 5;
   }

   @Override
   public double getSpellCooldownMultiplier() {
      return 0.25;
   }

   @Override
   public boolean skipsSpellChant(boolean combatSlot, int slotMode) {
      return combatSlot ? slotMode == FairyState.MODE_MELEE
         : slotMode == FairyState.MODE_SELF_HEAL || slotMode == FairyState.MODE_HEAL;
   }

   @Override
   public InteractionResult mobInteract(Player player, InteractionHand hand) {
      if (!this.isTame() && this.isTamingItemFor(player.getItemInHand(hand))) {
         return super.mobInteract(player, hand);
      }
      if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && FairyHelper.isOwner(this, player)
         && !this.level().isClientSide && !this.isCurtsying()) {
         this.cycleBehaviour(player);
      }
      return InteractionResult.sidedSuccess(this.level().isClientSide);
   }

   @Override
   protected MutableComponent getTamingSuccessMessage() {
      return Component.translatable("message.fairy_spellbook.special_fairy_contract", this.getType().getDescription());
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return null;
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return null;
   }

   @Override
   protected SoundEvent getDeathSound() {
      return null;
   }

   @Override
   public boolean canUseBarrageAttack() {
      return false;
   }

   @Override
   public boolean hasFixedSpellLoadout() {
      return true;
   }

   protected final void initializeLoadout(boolean autoAttack, List<String> ranged, List<String> melee,
      List<String> selfBuff, List<String> selfHeal, List<String> heal) {
      FairyState state = this.getFairyState();
      state.setAutoAttackEnabled(autoAttack);
      int combatSlots = ranged.size() + melee.size() + selfBuff.size();
      state.setSpellSlotLayout(combatSlots + selfHeal.size() + heal.size(), combatSlots);
      int slot = this.fillSlots(state, 0, FairyState.MODE_RANGED, ranged);
      slot = this.fillSlots(state, slot, FairyState.MODE_MELEE, melee);
      slot = this.fillSlots(state, slot, FairyState.MODE_SELF_BUFF, selfBuff);
      slot = this.fillSlots(state, slot, FairyState.MODE_SELF_HEAL, selfHeal);
      this.fillSlots(state, slot, FairyState.MODE_HEAL, heal);
   }

   protected int fixedSpellLevel(String id, int maxLevel) {
      return maxLevel;
   }

   private int fillSlots(FairyState state, int firstSlot, int mode, List<String> spellIds) {
      int slot = firstSlot;
      for (String id : spellIds) {
         var spell = SpellRegistry.getSpell(ResourceLocation.tryParse(id));
         ItemStack scroll = ItemStack.EMPTY;
         if (spell != null && spell != SpellRegistry.none()) {
            scroll = new ItemStack(ItemRegistry.SCROLL.get());
            int level = this.fixedSpellLevel(id, Math.max(1, spell.getMaxLevel()));
            ISpellContainer.createScrollContainer(spell, level, scroll);
         }
         state.setSlotMode(slot, mode);
         state.setSpell(slot++, scroll);
      }
      return slot;
   }
}
