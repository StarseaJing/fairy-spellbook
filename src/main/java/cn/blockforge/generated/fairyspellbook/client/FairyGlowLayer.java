package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 给法术召唤出来的女仆妖精加一层自发光、半透明的渲染（类似 Iron's Spells 召唤骏马的灵体效果）。
 * 只对 {@link TamableFairyEntity#isSummonedFairy()} 为真的妖精生效，普通驯服妖精不受影响。
 */
public class FairyGlowLayer extends RenderLayer<TamableFairyEntity, TamableFairyModelWrapper> {
   private final TamableFairyRenderer renderer;

   public FairyGlowLayer(TamableFairyRenderer renderer) {
      super(renderer);
      this.renderer = renderer;
   }

   @Override
   public void render(
      PoseStack poseStack,
      MultiBufferSource buffer,
      int packedLight,
      TamableFairyEntity entity,
      float limbSwing,
      float limbSwingAmount,
      float partialTicks,
      float ageInTicks,
      float netHeadYaw,
      float headPitch
   ) {
      if (!entity.isSummonedFairy()) {
         return;
      }

      ResourceLocation texture = this.renderer.getTextureLocation(entity);
      VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(texture));
      float alpha = 0.5F + 0.15F * Mth.sin(ageInTicks * 0.25F);
      // 用全亮光照（0xF000F0）渲染，暗处也能看出这层光晕在发光。
      int color = net.minecraft.util.FastColor.ARGB32.colorFromFloat(alpha, 0.8F, 1.0F, 0.92F);
      this.getParentModel().renderToBuffer(poseStack, consumer, 15728880, OverlayTexture.NO_OVERLAY, color);
   }
}
