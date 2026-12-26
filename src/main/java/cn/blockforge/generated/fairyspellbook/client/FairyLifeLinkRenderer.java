package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import org.joml.Matrix4f;

/**
 * 生命联结的绿色光带特效：两个同主人、都带有生命联结效果的女仆妖精之间，
 * 连一条半透明、微微扭曲的绿色光带。只在客户端渲染，不产生服务端实体。
 */
@EventBusSubscriber(
   modid = "fairy_spellbook",
   bus = Bus.FORGE,
   value = {Dist.CLIENT}
)
public final class FairyLifeLinkRenderer {
   private static final double SEARCH_RANGE = 64.0;
   private static final double MAX_LINK_DISTANCE = 40.0;
   private static final int SEGMENTS_PER_BLOCK = 4;
   private static final int MIN_SEGMENTS = 10;
   private static final int MAX_SEGMENTS = 48;
   private static final double BAND_WIDTH = 0.13;

   private FairyLifeLinkRenderer() {
   }

   @SubscribeEvent
   public static void onRenderLevelStage(RenderLevelStageEvent event) {
      if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
         return;
      }

      Minecraft mc = Minecraft.getInstance();
      ClientLevel level = mc.level;
      if (level == null || mc.player == null) {
         return;
      }

      List<TamableFairyEntity> fairies = level.getEntitiesOfClass(
         TamableFairyEntity.class,
         mc.player.getBoundingBox().inflate(SEARCH_RANGE),
         fairy -> fairy.isAlive()
            && fairy.isTame()
            && fairy.getOwnerUUID() != null
            && fairy.hasEffect(FairySpellbook.LIFE_LINK_EFFECT.get())
      );
      if (fairies.size() < 2) {
         return;
      }

      Map<UUID, List<TamableFairyEntity>> byOwner = new HashMap<>();
      for (TamableFairyEntity fairy : fairies) {
         byOwner.computeIfAbsent(fairy.getOwnerUUID(), key -> new ArrayList<>()).add(fairy);
      }

      float partialTick = event.getPartialTick();
      Vec3 camera = event.getCamera().getPosition();
      float time = (level.getGameTime() + partialTick) * 0.08F;

      List<Vec3[]> links = new ArrayList<>();
      List<Float> phases = new ArrayList<>();
      for (List<TamableFairyEntity> group : byOwner.values()) {
         if (group.size() < 2) {
            continue;
         }

         for (int i = 0; i < group.size(); i++) {
            TamableFairyEntity a = group.get(i);
            Vec3 posA = a.getPosition(partialTick).add(0.0, a.getBbHeight() * 0.55, 0.0);
            for (int j = i + 1; j < group.size(); j++) {
               TamableFairyEntity b = group.get(j);
               Vec3 posB = b.getPosition(partialTick).add(0.0, b.getBbHeight() * 0.55, 0.0);
               double distance = posA.distanceTo(posB);
               if (distance < 0.05 || distance > MAX_LINK_DISTANCE) {
                  continue;
               }

               links.add(new Vec3[]{posA, posB});
               phases.add((float)((a.getId() * 31 + b.getId() * 17) % 360) * 0.01745F);
            }
         }
      }

      if (links.isEmpty()) {
         return;
      }

      MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
      VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugQuads());
      PoseStack poseStack = event.getPoseStack();
      poseStack.pushPose();
      poseStack.translate(-camera.x, -camera.y, -camera.z);
      Matrix4f matrix = poseStack.last().pose();

      for (int i = 0; i < links.size(); i++) {
         drawRibbon(consumer, matrix, links.get(i)[0], links.get(i)[1], camera, time, phases.get(i));
      }

      poseStack.popPose();
      bufferSource.endBatch(RenderType.debugQuads());
   }

   /** 画一条从 from 到 to 的波浪形半透明绿色光带，沿途稍微扭转、两端淡出。 */
   private static void drawRibbon(VertexConsumer consumer, Matrix4f matrix, Vec3 from, Vec3 to, Vec3 camera, float time, float phase) {
      Vec3 axis = to.subtract(from);
      double length = axis.length();
      if (length < 0.05) {
         return;
      }

      Vec3 dir = axis.scale(1.0 / length);
      Vec3 mid = from.add(to).scale(0.5);
      Vec3 view = camera.subtract(mid);
      if (view.lengthSqr() < 1.0E-4) {
         view = new Vec3(0.0, 1.0, 0.0);
      }

      view = view.normalize();
      Vec3 side = dir.cross(view);
      if (side.lengthSqr() < 1.0E-4) {
         side = dir.cross(new Vec3(0.0, 1.0, 0.0));
         if (side.lengthSqr() < 1.0E-4) {
            side = new Vec3(1.0, 0.0, 0.0);
         }
      }

      side = side.normalize();
      Vec3 up = side.cross(dir).normalize();
      int segments = Mth.clamp((int)(length * SEGMENTS_PER_BLOCK), MIN_SEGMENTS, MAX_SEGMENTS);
      double phaseD = phase;
      double red = 0.32;
      double green = 0.96;
      double blue = 0.48;

      Vec3 prevLeft = null;
      Vec3 prevRight = null;
      float prevAlpha = 0.0F;

      for (int i = 0; i <= segments; i++) {
         double t = (double)i / (double)segments;
         double envelope = Math.sin(Math.PI * t);
         double waveSide = Math.sin(t * 6.5 + time * 1.7 + phaseD) * 0.16 * (0.35 + 0.65 * envelope);
         double waveUp = Math.sin(t * 9.0 - time * 1.2 + phaseD * 1.7) * 0.07 * (0.35 + 0.65 * envelope);
         // 把带子绕连线方向扭转，形成微微扭曲的效果。
         double twist = Math.sin(t * 3.5 + time * 0.9 + phaseD) * 0.7;
         double cos = Math.cos(twist);
         double sin = Math.sin(twist);
         Vec3 sideN = side.scale(cos).add(up.scale(sin)).normalize();
         Vec3 center = from.add(axis.scale(t)).add(side.scale(waveSide)).add(up.scale(waveUp));
         double halfWidth = BAND_WIDTH * (0.35 + 0.65 * envelope);
         Vec3 left = center.add(sideN.scale(halfWidth));
         Vec3 right = center.subtract(sideN.scale(halfWidth));
         float alpha = (float)(0.55 * (0.25 + 0.75 * envelope));

         if (prevLeft != null) {
            addVertex(consumer, matrix, prevLeft, red, green, blue, prevAlpha);
            addVertex(consumer, matrix, prevRight, red, green, blue, prevAlpha);
            addVertex(consumer, matrix, right, red, green, blue, alpha);
            addVertex(consumer, matrix, left, red, green, blue, alpha);
         }

         prevLeft = left;
         prevRight = right;
         prevAlpha = alpha;
      }
   }

   private static void addVertex(VertexConsumer consumer, Matrix4f matrix, Vec3 pos, double red, double green, double blue, float alpha) {
      consumer.vertex(matrix, (float)pos.x, (float)pos.y, (float)pos.z)
         .color((float)red, (float)green, (float)blue, alpha)
         .endVertex();
   }
}
