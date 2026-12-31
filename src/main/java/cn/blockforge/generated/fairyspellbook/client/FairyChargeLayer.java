package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.redspace.ironsspellbooks.entity.spells.fire_arrow.FireArrowRenderer;
import io.redspace.ironsspellbooks.entity.spells.lightning_lance.LightningLanceRenderer;
import io.redspace.ironsspellbooks.entity.spells.magic_arrow.MagicArrowRenderer;
import io.redspace.ironsspellbooks.entity.spells.poison_arrow.PoisonArrowRenderer;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;

final class FairyChargeLayer extends RenderLayer<TamableFairyEntity, TamableFairyModelWrapper> {
   private enum Charge { MAGIC_ARROW, FIRE_ARROW, POISON_ARROW, LIGHTNING_LANCE }

   private static final Map<String, Charge> CHARGES = Map.of(
      "irons_spellbooks:magic_arrow", Charge.MAGIC_ARROW,
      "irons_spellbooks:fire_arrow", Charge.FIRE_ARROW,
      "irons_spellbooks:poison_arrow", Charge.POISON_ARROW,
      "irons_spellbooks:lightning_lance", Charge.LIGHTNING_LANCE
   );

   FairyChargeLayer(RenderLayerParent<TamableFairyEntity, TamableFairyModelWrapper> parent) {
      super(parent);
   }

   @Override
   public void render(PoseStack pose, MultiBufferSource buffers, int light, TamableFairyEntity fairy,
      float limbSwing, float limbSwingAmount, float partialTick, float age, float headYaw, float headPitch) {
      if (!fairy.isAlive() || fairy.isInvisible() || fairy.isSinging() || fairy.isCurtsying()) return;
      var cast = fairy.getCastAnimation();
      if (!cast.getBoolean("Timed") || cast.getBoolean("Finish")) return;

      Charge charge = CHARGES.get(cast.getString("Spell"));
      if (charge == null) return;

      pose.pushPose();
      try {
         // The old fairy casts use the right-hand animation. Use the same model axes as Iron's charge layer.
         if (!this.getParentModel().applyArmTransform(HumanoidArm.RIGHT, pose)) return;
         boolean lance = charge == Charge.LIGHTNING_LANCE;
         pose.translate(lance ? -3.0F / 32.0F : 1.0F / 32.0F, 0.5F, 0.0F);
         pose.mulPose(Axis.YP.rotationDegrees(180.0F));
         if (!lance) pose.mulPose(Axis.XP.rotationDegrees(90.0F));

         switch (charge) {
            case MAGIC_ARROW -> MagicArrowRenderer.renderModel(pose, buffers);
            case FIRE_ARROW -> FireArrowRenderer.renderModel(pose, buffers);
            case POISON_ARROW -> PoisonArrowRenderer.renderModel(pose, buffers, light);
            case LIGHTNING_LANCE -> LightningLanceRenderer.renderModel(pose, buffers, fairy.tickCount);
         }
      } finally {
         pose.popPose();
      }
   }
}
