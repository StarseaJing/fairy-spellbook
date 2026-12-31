package cn.blockforge.generated.fairyspellbook.compat;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.github.tartaricacid.touhoulittlemaid.init.InitEntities;
import io.redspace.ironsspellbooks.registries.AttributeRegistry;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;

/** 生灵颂歌可增强车万女仆的法力恢复及冷却缩减；只补齐尚未注册的铁魔法属性。 */
public final class MaidAttributes {
   private MaidAttributes() {
   }

   public static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
      EntityType<EntityMaid> maidType = InitEntities.MAID.get();
      addIfAbsent(event, maidType, AttributeRegistry.MANA_REGEN);
      addIfAbsent(event, maidType, io.redspace.skillcasting.registry.SkillcastingAttributes.COOLDOWN_REDUCTION);
   }

   private static void addIfAbsent(EntityAttributeModificationEvent event, EntityType<? extends LivingEntity> type, Holder<Attribute> attribute) {
      if (type == null || attribute == null || event.has(type, attribute)) {
         return;
      }

      event.add(type, attribute);
   }
}
