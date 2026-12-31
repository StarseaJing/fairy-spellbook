package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.github.tartaricacid.simplebedrockmodel.client.bedrock.model.BedrockPart;
import com.github.tartaricacid.touhoulittlemaid.client.model.bedrock.SimpleBedrockModel;
import com.github.tartaricacid.touhoulittlemaid.client.resource.BedrockModelLoader;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/**
 * 驯服女仆妖精的新模型（magical_maid_fairy.json）：
 * 平时播放飞行/行走/扇翅膀的待机动作；唱「生灵颂歌」时停掉所有其他动画，只播放 iss_fairy.animation.json 里的 iss.singing1~4。
 */
public class TamableFairyModelWrapper extends EntityModel<TamableFairyEntity> implements ArmedModel {
   private static final float DEG_TO_RAD = (float)(Math.PI / 180.0);
   private static final float POSITION_SCALE = 1.0F / 16.0F;
   private final ResourceLocation modelLocation;
   @Nullable
   private SimpleBedrockModel<?> cachedDelegate;

   public TamableFairyModelWrapper(ResourceLocation modelLocation) {
      super(RenderType::entityCutoutNoCull);
      this.modelLocation = modelLocation;
   }

   @Nullable
   private SimpleBedrockModel<?> resolveDelegate() {
      SimpleBedrockModel<?> loaded = BedrockModelLoader.getModel(this.modelLocation);
      if (loaded != null) {
         this.cachedDelegate = loaded;
      }

      return this.cachedDelegate;
   }

   public void setupAnim(TamableFairyEntity entityIn, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
      SimpleBedrockModel<?> delegate = this.resolveDelegate();
      if (delegate == null) {
         return;
      }

      if (entityIn.isCurtsying()) {
         this.resetParts(delegate);
         BedrockPart blink = delegate.getPart("blink");
         if (blink != SimpleBedrockModel.EMPTY) {
            blink.visible = false;
         }
         float partialTick = Mth.clamp(ageInTicks - entityIn.tickCount, 0.0F, 1.0F);
         FairyAnimations.Frame frame = FairyAnimations.curtsyFrame(entityIn.getCurtsyTicksLeft(), partialTick);
         if (frame != null) {
            this.applyAnimation(delegate, frame.animation(), frame.seconds());
         }
         return;
      }

      // 生灵颂歌期间：所有平时动画（待机、飞行、行走、扇翅、眨眼）一律停掉，
      // 先把所有分组还原成初始姿势，再只播放歌唱动画，避免任何分组被别的动画覆盖或叠加。
      int singing = entityIn.getSingingAnim();
      if (singing > 0) {
         this.resetParts(delegate);
         BedrockPart singingBlink = delegate.getPart("blink");
         if (singingBlink != null && singingBlink != SimpleBedrockModel.EMPTY) {
            // 歌唱动画里的 blink 骨骼只有位置和缩放，不控制显隐；显隐由这里决定。
            // blink 是闭眼那一层贴图，唱歌期间一直显示它，眼睛保持闭着。
            singingBlink.visible = true;
         }

         FairyAnimations.Anim songAnim = FairyAnimations.get(singing);
         if (songAnim != null) {
            this.applyAnimation(delegate, songAnim, ageInTicks / 20.0F, entityIn.getId());
         }

         return;
      }

      this.resetParts(delegate);
      BedrockPart head = delegate.getPart("head");
      BedrockPart blink = delegate.getPart("blink");
      BedrockPart armLeft = delegate.getPart("left_arm");
      BedrockPart armRight = delegate.getPart("right_arm");
      BedrockPart legLeft = delegate.getPart("left_leg");
      BedrockPart legRight = delegate.getPart("right_leg");
      BedrockPart wingLeft = delegate.getPart("wingLeft");
      BedrockPart wingRight = delegate.getPart("wingRight");

      if (head != SimpleBedrockModel.EMPTY) {
         head.xRot = headPitch * DEG_TO_RAD;
         head.yRot = netHeadYaw * DEG_TO_RAD;
      }

      if (armLeft != SimpleBedrockModel.EMPTY) {
         armLeft.zRot = Mth.cos(ageInTicks * 0.05F) * 0.05F - 0.4F;
      }

      if (armRight != SimpleBedrockModel.EMPTY) {
         armRight.zRot = -Mth.cos(ageInTicks * 0.05F) * 0.05F + 0.4F;
      }

      if (entityIn.onGround()) {
         if (legLeft != SimpleBedrockModel.EMPTY) {
            legLeft.xRot = Mth.cos(limbSwing * 0.67F) * 0.3F * limbSwingAmount;
         }

         if (legRight != SimpleBedrockModel.EMPTY) {
            legRight.xRot = -Mth.cos(limbSwing * 0.67F) * 0.3F * limbSwingAmount;
         }

         if (armLeft != SimpleBedrockModel.EMPTY) {
            armLeft.xRot = -Mth.cos(limbSwing * 0.67F) * 0.7F * limbSwingAmount;
         }

         if (armRight != SimpleBedrockModel.EMPTY) {
            armRight.xRot = Mth.cos(limbSwing * 0.67F) * 0.7F * limbSwingAmount;
         }

         if (wingLeft != SimpleBedrockModel.EMPTY) {
            wingLeft.yRot = -Mth.cos(ageInTicks * 0.3F) * 0.2F + 1.0F;
         }

         if (wingRight != SimpleBedrockModel.EMPTY) {
            wingRight.yRot = Mth.cos(ageInTicks * 0.3F) * 0.2F - 1.0F;
         }
      } else {
         if (legLeft != SimpleBedrockModel.EMPTY) {
            legLeft.xRot = 0.0F;
         }

         if (legRight != SimpleBedrockModel.EMPTY) {
            legRight.xRot = 0.0F;
         }

         if (armLeft != SimpleBedrockModel.EMPTY) {
            armLeft.xRot = (float)(-Math.PI / 18);
         }

         if (armRight != SimpleBedrockModel.EMPTY) {
            armRight.xRot = (float)(-Math.PI / 18);
         }

         if (head != SimpleBedrockModel.EMPTY) {
            head.xRot -= 0.13962634F;
         }

         if (wingLeft != SimpleBedrockModel.EMPTY) {
            wingLeft.yRot = -Mth.cos(ageInTicks * 0.5F) * 0.4F + 1.2F;
         }

         if (wingRight != SimpleBedrockModel.EMPTY) {
            wingRight.yRot = Mth.cos(ageInTicks * 0.5F) * 0.4F - 1.2F;
         }
      }

      float remainder = ageInTicks % 60.0F;
      if (blink != SimpleBedrockModel.EMPTY) {
         blink.visible = 55.0F < remainder && remainder < 60.0F;
      }

      // 只覆盖施法片段实际控制的骨骼；未写入片段的翅膀、腿等仍使用普通姿势。
      FairyAnimations.Frame frame = FairyAnimations.castFrame(entityIn, Mth.clamp(ageInTicks - entityIn.tickCount, 0.0F, 1.0F));
      if (frame != null) {
         this.applyAnimation(delegate, frame.animation(), frame.seconds());
      }
   }

   private void resetParts(SimpleBedrockModel<?> delegate) {
      for (Map.Entry<String, BedrockPart> entry : delegate.getModelMap().entrySet()) {
         BedrockPart part = entry.getValue();
         if (part == null) {
            continue;
         }

         part.xRot = part.initRotX;
         part.yRot = part.initRotY;
         part.zRot = part.initRotZ;
         part.offsetX = 0.0F;
         part.offsetY = 0.0F;
         part.offsetZ = 0.0F;
         part.xScale = 1.0F;
         part.yScale = 1.0F;
         part.zScale = 1.0F;
         part.visible = true;
      }
   }

   private void applyAnimation(SimpleBedrockModel<?> delegate, FairyAnimations.Anim anim, float timeInSeconds, int offsetSeed) {
      // 只有歌唱使用错开的相位，瞬发和收尾从第一个关键帧开始。
      this.applyAnimation(delegate, anim, timeInSeconds + (float)((offsetSeed % 20) - 10) * 0.1F);
   }

   private void applyAnimation(SimpleBedrockModel<?> delegate, FairyAnimations.Anim anim, float time) {
      float[] sample = new float[3];

      for (Map.Entry<String, FairyAnimations.BoneAnim> entry : anim.bones.entrySet()) {
         BedrockPart part = delegate.getPart(entry.getKey());
         if (part == null || part == SimpleBedrockModel.EMPTY) {
            continue;
         }

         FairyAnimations.BoneAnim bone = entry.getValue();
         if (bone.rotation != null) {
            bone.rotation.sample(time, anim.length, sample);
            // 动画文件里的关键帧角度是「在模型静止姿势上再转多少度」的相对值（Blockbench 就是这么存的），
            // 所以要叠加到骨骼自己的初始角度上。之前直接覆盖，会让翅膀从 70° 硬变成 0~20°、
            // 手臂也丢掉 ±15° 的基础角，看上去就像平时那套动画还在乱动。
            part.xRot = part.initRotX + sample[0] * DEG_TO_RAD;
            part.yRot = part.initRotY + sample[1] * DEG_TO_RAD;
            part.zRot = part.initRotZ + sample[2] * DEG_TO_RAD;
         }

         if (bone.position != null) {
            bone.position.sample(time, anim.length, sample);
            // 模型加载时（SimpleBedrockModel）把 Bedrock 的 Y 轴翻成了 Minecraft 的“向下为正”，
            // 而动画文件里的 position 是 Blockbench 的“向上为正”，所以 Y 方向要取反。
            // 之前没取反，iss.singing4 里唯一有非零 Y 位移的 left_forearm（+0.617 像素）被压低了
            // 约 1.2 像素，看起来就是左手偏位；Root 的上下浮动方向也反了。
            part.offsetX = sample[0] * POSITION_SCALE;
            part.offsetY = -sample[1] * POSITION_SCALE;
            part.offsetZ = sample[2] * POSITION_SCALE;
         }

         if (bone.scale != null) {
            bone.scale.sample(time, anim.length, sample);
            part.xScale = sample[0];
            part.yScale = sample[1];
            part.zScale = sample[2];
         }
      }
   }

   @Override
   public void translateToHand(HumanoidArm hand, PoseStack poseStack) {
      this.applyArmTransform(hand, poseStack);
   }

   boolean applyArmTransform(HumanoidArm hand, PoseStack poseStack) {
      SimpleBedrockModel<?> delegate = this.resolveDelegate();
      if (delegate == null) {
         return false;
      }

      BedrockPart arm = delegate.getPart(hand == HumanoidArm.LEFT ? "left_arm" : "right_arm");
      if (arm == SimpleBedrockModel.EMPTY) return false;
      applyBoneTransform(arm, poseStack);
      return true;
   }

   private static void applyBoneTransform(BedrockPart part, PoseStack poseStack) {
      // Bedrock bone coordinates are relative to the parent. Use the animated render transform.
      BedrockPart parent = part.getParent();
      if (parent != null) {
         applyBoneTransform(parent, poseStack);
      }
      part.translateAndRotateAndScale(poseStack);
   }

   public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
      SimpleBedrockModel<?> delegate = this.resolveDelegate();
      if (delegate != null) {
         delegate.renderToBuffer(poseStack, buffer, packedLight, packedOverlay, color);
      }
   }
}
