package cn.blockforge.generated.fairyspellbook.compat.jade;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Jade 自行发现此入口。没有安装 Jade 时，模组的初始化和实体类都不引用这些接口。 */
@WailaPlugin
public final class FairyJadePlugin implements IWailaPlugin {
   @Override
   public void registerClient(IWailaClientRegistration registration) {
      registration.registerEntityComponent(Behaviour.INSTANCE, TamableFairyEntity.class);
   }

   private enum Behaviour implements IEntityComponentProvider {
      INSTANCE;

      private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "behaviour");

      @Override
      public ResourceLocation getUid() {
         return UID;
      }

      @Override
      public void appendTooltip(ITooltip tooltip, EntityAccessor accessor, IPluginConfig config) {
         // 行动模式已随实体同步，客户端直接读取，避免向服务器额外请求 NBT。
         if (accessor.getEntity() instanceof TamableFairyEntity fairy) {
            String key = TamableFairyEntity.behaviourMessageKey(fairy.getBehaviour());
            tooltip.add(Component.translatable("gui.fairy_spellbook.action_mode")
               .append(" ").append(Component.translatable(key).withStyle(ChatFormatting.GRAY)));
         }
      }
   }
}
