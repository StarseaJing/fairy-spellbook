package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/**
 * 琪露诺的模型包装：模型骨骼名和女仆妖精一致，直接复用 {@link TamableFairyModelWrapper} 的待机、
 * 飞行、施法与歌唱动画调用逻辑。
 */
public class CirnoModelWrapper extends EntityModel<CirnoEntity> {
   private final TamableFairyModelWrapper delegate;

   public CirnoModelWrapper(ResourceLocation modelLocation) {
      super(RenderType::entityCutoutNoCull);
      this.delegate = new TamableFairyModelWrapper(modelLocation);
   }

   @Override
   public void setupAnim(CirnoEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      this.delegate.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
   }

   @Override
   public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha) {
      this.delegate.renderToBuffer(poseStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
   }
}
