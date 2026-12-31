package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.LunaEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

/**
 * 驯服后的女仆妖精：模型换成 magical_maid_fairy.json，
 * 18 种贴图换成 assets/fairy_spellbook/textures/entity/maid_fairy/maid_fairy_0~17.png。
 */
public class TamableFairyRenderer extends MobRenderer<TamableFairyEntity, TamableFairyModelWrapper> {
   public static final ResourceLocation MODEL_ID = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "bedrock/entity/magical_maid_fairy");
   private static final ResourceLocation LUNA_TEXTURE =
      ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/entity/maid_fairy/luna.png");
   private static final ResourceLocation YORU_TEXTURE =
      ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/entity/maid_fairy/yoru.png");
   private static final int VARIANT_COUNT = 18;
   private static final ResourceLocation[] TEXTURES = createTextures();

   public TamableFairyRenderer(Context context) {
      super(context, new TamableFairyModelWrapper(MODEL_ID), 0.5F);
      this.addLayer(new FairyGlowLayer(this));
      this.addLayer(new FairyChargeLayer(this));
   }

   private static ResourceLocation[] createTextures() {
      ResourceLocation[] textures = new ResourceLocation[VARIANT_COUNT];

      for (int i = 0; i < VARIANT_COUNT; i++) {
         textures[i] = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/entity/maid_fairy/maid_fairy_" + i + ".png");
      }

      return textures;
   }

   protected void setupRotations(TamableFairyEntity fairy, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks, float scale) {
      super.setupRotations(fairy, poseStack, ageInTicks, rotationYaw, partialTicks, scale);
      // 唱歌和行礼时保持正立，不叠加飞行时的前倾姿态。
      if (!fairy.onGround() && !fairy.isSinging() && !fairy.isCurtsying()) {
         poseStack.mulPose(Axis.XN.rotationDegrees(8.0F));
      }
   }

   @Override
   protected boolean shouldShowName(TamableFairyEntity fairy) {
      return fairy.hasCustomName() && this.entityRenderDispatcher.crosshairPickEntity == fairy && super.shouldShowName(fairy);
   }

   public ResourceLocation getTextureLocation(TamableFairyEntity entity) {
      if (entity instanceof LunaEntity) {
         return LUNA_TEXTURE;
      }
      if (entity instanceof YoruEntity) {
         return YORU_TEXTURE;
      }
      int index = Math.floorMod(entity.getFairyTypeOrdinal(), VARIANT_COUNT);
      return TEXTURES[index];
   }
}
