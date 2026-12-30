package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxPreview;
import com.github.tartaricacid.simplebedrockmodel.client.manager.BedrockEntityModelRegisterEvent;
import com.github.tartaricacid.touhoulittlemaid.client.model.bedrock.SimpleBedrockModel;
import java.io.InputStream;
import net.minecraft.world.entity.EntityType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(
   modid = "fairy_spellbook",
   value = {Dist.CLIENT}
)
public final class ClientSetup {
   private ClientSetup() {
   }

   @SubscribeEvent
   public static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
      event.register(FairySpellbook.FAIRY_MENU.get(), FairySpellScreen::new);
   }

   /** 把女仆妖精的新基岩模型注册进东方小女仆的模型表里，渲染时就能按模型 ID 取到它。 */
   @SuppressWarnings({"rawtypes", "unchecked"})
   @SubscribeEvent
   public static void onRegisterBedrockModels(BedrockEntityModelRegisterEvent event) {
      java.util.function.Function<InputStream, SimpleBedrockModel> factory = SimpleBedrockModel::new;
      event.register(TamableFairyRenderer.MODEL_ID, (java.util.function.Function)factory);
      event.register(CirnoRenderer.MODEL_ID, (java.util.function.Function)factory);
   }

   @SubscribeEvent
   public static void onRegisterRenderers(RegisterRenderers event) {
      event.registerEntityRenderer((EntityType)FairySpellbook.TAMABLE_FAIRY.get(), TamableFairyRenderer::new);
      event.registerEntityRenderer((EntityType)FairySpellbook.CIRNO.get(), CirnoRenderer::new);
      event.registerEntityRenderer(FairySpellbook.LUNA.get(), TamableFairyRenderer::new);
      event.registerEntityRenderer(FairySpellbook.YORU.get(), TamableFairyRenderer::new);
      event.registerEntityRenderer(FairySpellbook.SUMMONED_FAIRY.get(), TamableFairyRenderer::new);
      event.registerEntityRenderer(FairySpellbook.SUMMONED_CIRNO.get(), CirnoRenderer::new);
   }

   @SubscribeEvent
   public static void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
      event.register(FairyBoxPreview.class, ClientFairyBoxPreview::new);
   }
}
