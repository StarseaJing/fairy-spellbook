package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * 琪露诺：模型使用 cirno.json，贴图使用 textures/entity/cirno.png。
 * 召唤物发光层只服务于女仆妖精的召唤物，这里不需要。
 */
public class CirnoRenderer extends MobRenderer<CirnoEntity, CirnoModelWrapper> {
   public static final ResourceLocation MODEL_ID = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "bedrock/entity/cirno");
   private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "textures/entity/cirno.png");

   public CirnoRenderer(Context context) {
      super(context, new CirnoModelWrapper(MODEL_ID), 0.5F);
   }

   @Override
   protected void setupRotations(CirnoEntity entity, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTicks, float scale) {
      super.setupRotations(entity, poseStack, ageInTicks, rotationYaw, partialTicks, scale);
      if (!entity.onGround() && !entity.isSinging()) {
         poseStack.mulPose(Axis.XN.rotationDegrees(8.0F));
      }
   }

   @Override
   public ResourceLocation getTextureLocation(CirnoEntity entity) {
      return TEXTURE;
   }
}
