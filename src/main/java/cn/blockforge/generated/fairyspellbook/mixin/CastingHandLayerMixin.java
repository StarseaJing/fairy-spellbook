package cn.blockforge.generated.fairyspellbook.mixin;

import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "io.redspace.skillcasting.client.render.CastingHandLayer", remap = false)
abstract class CastingHandLayerMixin extends RenderLayer<LivingEntity, EntityModel<LivingEntity>> {
   protected CastingHandLayerMixin(RenderLayerParent<LivingEntity, EntityModel<LivingEntity>> parent) {
      super(parent);
   }

   @Inject(
      method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
      at = @At("HEAD"),
      cancellable = true,
      require = 0,
      remap = false
   )
   private void fairySpellbook$skipUnsupportedHandModel(CallbackInfo ci) {
      // Ice Shadow can replace its humanoid model after Skillcasting attaches the hand layer.
      if (!(this.getParentModel() instanceof ArmedModel)) {
         ci.cancel();
      }
   }
}
