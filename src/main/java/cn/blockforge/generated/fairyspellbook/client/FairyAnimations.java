package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

/**
 * 读取 assets/fairy_spellbook/animations/iss_fairy.animation.json 里女仆妖精的歌唱动画
 * （iss.singing1 / iss.singing2 / iss.singing3 / iss.singing4），在客户端按时间插值出每根骨骼的旋转、位移和缩放。
 * 关键帧的 lerp_mode（linear / catmullrom / step）也会按动画文件里的设置生效。
 */
public final class FairyAnimations {
   private static final ResourceLocation ANIMATION_FILE = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "animations/iss_fairy.animation.json");
   private static final float DEFAULT_LENGTH = 5.0F;
   private static final int MODE_LINEAR = 0;
   private static final int MODE_CATMULLROM = 1;
   private static final int MODE_STEP = 2;
   @Nullable
   private static Map<String, Anim> animations;

   private FairyAnimations() {
   }

   /** index：1/2/3/4 分别对应 iss.singing1 ~ iss.singing4，0 或找不到时返回 null。 */
   @Nullable
   public static Anim get(int index) {
      if (index <= 0 || index > 4) {
         return null;
      }

      Map<String, Anim> loaded = load();
      if (loaded == null) {
         return null;
      }

      Anim anim = loaded.get("iss:singing" + index);
      if (anim == null) {
         anim = loaded.get("singing" + index);
      }

      return anim;
   }

   private static final Map<String, List<Anim>> castClips = new HashMap<>();

   public record Frame(Anim animation, float seconds) {}

   @Nullable
   public static Frame curtsyFrame(long ticksLeft, float partialTick) {
      Map<String, Anim> loaded = load();
      Anim clip = loaded == null ? null : loaded.get("curtsy");
      if (clip == null) return null;
      float seconds = clip.length - (ticksLeft - partialTick) / 20.0F;
      return new Frame(clip, Math.max(0.0F, seconds));
   }

   /** 按法术声明的生物动作分段查找；不使用玩家动作、近战动作或按法术类型猜测的替代动作。 */
   @Nullable
   public static Frame castFrame(cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity fairy, float partialTick) {
      var event = fairy.getCastAnimation();
      if (event.isEmpty() || !fairy.isAlive()) return null;
      Map<String, Anim> loaded = load();
      if (loaded == null) return null;
      String spellId = event.getString("Spell");
      boolean finish = event.getBoolean("Finish");
      boolean timed = event.getBoolean("Timed");
      float seconds = Math.max(0, fairy.level().getGameTime() - event.getLong("Start") + partialTick) / 20.0F;
      if (event.contains("Clip")) {
         Anim clip = loaded.get(event.getString("Clip"));
         return clip != null && seconds < clip.length ? new Frame(clip, seconds) : null;
      }
      String key = (finish ? "end/" : "start/") + spellId;
      List<Anim> clips = castClips.computeIfAbsent(key, ignored -> resolveClips(spellId, finish, loaded));
      for (Anim clip : clips) {
         if (seconds < clip.length || (timed && clip.loop)) return new Frame(clip, seconds);
         seconds -= clip.length;
      }
      return null;
   }

   // Forge 版的 GeckoLib 是铁魔法的运行时依赖。只在首次解析动作时读取 Stage，
   // 同时支持以公开字段或记录访问器暴露 animationName 的版本。
   private static List<Anim> resolveClips(String spellId, boolean finish, Map<String, Anim> loaded) {
      try {
         var spell = io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(spellId);
         if (spell == null || spell == io.redspace.ironsspellbooks.api.registry.SpellRegistry.none()) return List.of();
         var holder = finish ? spell.getCastFinishAnimation() : spell.getCastStartAnimation();
         if (holder == null || holder.isPass) return List.of();
         Optional<?> mob = holder.getForMob();
         if (mob.isEmpty()) return List.of();
         Object raw = mob.get();
         Iterable<?> stages = (Iterable<?>)raw.getClass().getMethod("getAnimationStages").invoke(raw);
         List<Anim> clips = new ArrayList<>();
         for (Object stage : stages) {
            String name;
            try {
               name = (String)stage.getClass().getField("animationName").get(stage);
            } catch (NoSuchFieldException missing) {
               name = (String)stage.getClass().getMethod("animationName").invoke(stage);
            }
            Anim anim = loaded.get("iss:" + name);
            if (anim == null) return List.of();
            clips.add(anim);
         }
         return List.copyOf(clips);
      } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
         FairySpellbook.LOGGER.debug("Cannot resolve fairy casting animation for {}", spellId, error);
         return List.of();
      }
   }

   @Nullable
   private static Map<String, Anim> load() {
      if (animations != null) return animations;
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null || minecraft.getResourceManager() == null) return null;
      Map<String, Anim> result = new HashMap<>();
      try {
         Optional<Resource> resource = minecraft.getResourceManager().getResource(ANIMATION_FILE);
         if (resource.isPresent()) {
            try (InputStream stream = resource.get().open()) {
               JsonObject root = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
               JsonObject anims = root.getAsJsonObject("animations");
               if (anims != null) {
                  for (Map.Entry<String, JsonElement> entry : anims.entrySet()) {
                     if (!entry.getValue().isJsonObject()) continue;
                     try {
                        result.put(entry.getKey(), parseAnim(entry.getValue().getAsJsonObject()));
                     } catch (RuntimeException invalid) {
                        FairySpellbook.LOGGER.debug("Invalid fairy animation {}", entry.getKey(), invalid);
                     }
                  }
               }
            }
         }
      } catch (Exception exception) {
         FairySpellbook.LOGGER.debug("Failed to load fairy animations", exception);
      }
      animations = result;
      return animations;
   }

   private static Anim parseAnim(JsonObject root) {
      boolean loop = false;
      if (root.has("loop") && root.get("loop").isJsonPrimitive()) {
         try {
            loop = root.get("loop").getAsBoolean();
         } catch (Exception ignored) {
         }
      }

      boolean lengthDeclared = false;
      float length = DEFAULT_LENGTH;
      if (root.has("animation_length") && root.get("animation_length").isJsonPrimitive()) {
         try {
            length = Math.max(0.05F, root.get("animation_length").getAsFloat());
            lengthDeclared = true;
         } catch (Exception ignored) {
         }
      }

      Map<String, BoneAnim> bones = new HashMap<>();
      float maxKeyTime = 0.0F;
      JsonObject bonesObject = root.has("bones") && root.get("bones").isJsonObject() ? root.getAsJsonObject("bones") : null;
      if (bonesObject != null) {
         for (Map.Entry<String, JsonElement> boneEntry : bonesObject.entrySet()) {
            if (!boneEntry.getValue().isJsonObject()) {
               continue;
            }

            JsonObject boneObject = boneEntry.getValue().getAsJsonObject();
            Channel rotation = parseChannel(boneObject.get("rotation"), loop, length);
            Channel position = parseChannel(boneObject.get("position"), loop, length);
            Channel scale = parseChannel(boneObject.get("scale"), loop, length);
            if (rotation == null && position == null && scale == null) {
               continue;
            }

            bones.put(boneEntry.getKey(), new BoneAnim(rotation, position, scale));
            maxKeyTime = Math.max(maxKeyTime, maxKeyTime(rotation));
            maxKeyTime = Math.max(maxKeyTime, maxKeyTime(position));
            maxKeyTime = Math.max(maxKeyTime, maxKeyTime(scale));
         }
      }

      if (!lengthDeclared) {
         length = Math.max(DEFAULT_LENGTH, maxKeyTime);
      }

      return new Anim(Math.max(0.05F, length), loop, bones);
   }

   private static float maxKeyTime(@Nullable Channel channel) {
      if (channel == null || channel.constValue != null || channel.times == null) {
         return 0.0F;
      }

      float max = 0.0F;
      for (float time : channel.times) {
         max = Math.max(max, time);
      }

      return max;
   }

   @Nullable
   private static Channel parseChannel(@Nullable JsonElement element, boolean loop, float length) {
      if (element == null || element.isJsonNull()) {
         return null;
      }

      if (element.isJsonArray()) {
         float[] vec = readVector(element);
         return vec == null ? null : Channel.constant(vec, loop);
      }

      if (element.isJsonPrimitive()) {
         try {
            float value = element.getAsFloat();
            return Channel.constant(new float[]{value, value, value}, loop);
         } catch (Exception ignored) {
            return null;
         }
      }

      if (!element.isJsonObject()) {
         return null;
      }

      List<Key> keys = new ArrayList<>();
      for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
         float time;
         try {
            time = Float.parseFloat(entry.getKey());
         } catch (Exception ignored) {
            continue;
         }

         JsonElement valueElement = entry.getValue();
         float[] vec = readVector(valueElement);
         if (vec != null) {
            keys.add(new Key(time, vec, readLerpMode(valueElement)));
         }
      }

      if (keys.isEmpty()) {
         return null;
      }

      keys.sort(Comparator.comparingDouble(key -> key.time));

      // 循环动画里，如果最后一个关键帧和第一个关键帧是同一个姿势（时间正好差一个循环长度），
      // 去掉这个重复帧，采样时会自动首尾相接，不会出现接缝处卡顿。
      if (loop && keys.size() > 2) {
         Key first = keys.get(0);
         Key last = keys.get(keys.size() - 1);
         if (Math.abs(last.time - (first.time + length)) < 0.01F && sameValue(first.value, last.value)) {
            keys.remove(keys.size() - 1);
         }
      }

      int count = keys.size();
      float[] times = new float[count];
      float[][] values = new float[count][];
      int[] modes = new int[count];
      for (int i = 0; i < count; i++) {
         times[i] = keys.get(i).time;
         values[i] = keys.get(i).value;
         modes[i] = keys.get(i).mode;
      }

      return new Channel(times, values, modes, null, loop);
   }

   private static boolean sameValue(float[] a, float[] b) {
      return Math.abs(a[0] - b[0]) < 1.0E-4F && Math.abs(a[1] - b[1]) < 1.0E-4F && Math.abs(a[2] - b[2]) < 1.0E-4F;
   }

   /** 读取关键帧上的 lerp_mode：catmullrom / smooth 走曲线，step 走阶梯，其余按直线插值。 */
   private static int readLerpMode(@Nullable JsonElement element) {
      if (element == null || !element.isJsonObject()) {
         return MODE_LINEAR;
      }

      JsonObject object = element.getAsJsonObject();
      if (!object.has("lerp_mode") || !object.get("lerp_mode").isJsonPrimitive()) {
         return MODE_LINEAR;
      }

      String mode = object.get("lerp_mode").getAsString();
      if ("catmullrom".equalsIgnoreCase(mode) || "smooth".equalsIgnoreCase(mode)) {
         return MODE_CATMULLROM;
      }

      return "step".equalsIgnoreCase(mode) ? MODE_STEP : MODE_LINEAR;
   }

   @Nullable
   private static float[] readVector(@Nullable JsonElement element) {
      if (element == null || element.isJsonNull()) {
         return null;
      }

      if (element.isJsonArray()) {
         JsonArray array = element.getAsJsonArray();
         if (array.size() < 3) {
            return null;
         }

         try {
            return new float[]{array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()};
         } catch (Exception ignored) {
            return null;
         }
      }

      if (element.isJsonObject()) {
         JsonObject object = element.getAsJsonObject();
         if (object.has("post")) {
            float[] vec = readVector(object.get("post"));
            if (vec != null) {
               return vec;
            }
         }

         if (object.has("pre")) {
            return readVector(object.get("pre"));
         }
      }

      return null;
   }

   public static final class Anim {
      public final float length;
      public final boolean loop;
      public final Map<String, BoneAnim> bones;

      private Anim(float length, boolean loop, Map<String, BoneAnim> bones) {
         this.length = length;
         this.loop = loop;
         this.bones = bones;
      }
   }

   public static final class BoneAnim {
      @Nullable
      public final Channel rotation;
      @Nullable
      public final Channel position;
      @Nullable
      public final Channel scale;

      private BoneAnim(@Nullable Channel rotation, @Nullable Channel position, @Nullable Channel scale) {
         this.rotation = rotation;
         this.position = position;
         this.scale = scale;
      }
   }

   public static final class Channel {
      @Nullable
      private final float[] times;
      @Nullable
      private final float[][] values;
      @Nullable
      private final int[] modes;
      @Nullable
      private final float[] constValue;
      private final boolean loop;

      private Channel(@Nullable float[] times, @Nullable float[][] values, @Nullable int[] modes, @Nullable float[] constValue, boolean loop) {
         this.times = times;
         this.values = values;
         this.modes = modes;
         this.constValue = constValue;
         this.loop = loop;
      }

      private static Channel constant(float[] value, boolean loop) {
         return new Channel(null, null, null, value, loop);
      }

      /** 取 t 秒时的插值结果；循环动画会按动画长度取模，关键帧的 lerp_mode 也会被应用。 */
      public void sample(float time, float length, float[] out) {
         if (this.constValue != null) {
            System.arraycopy(this.constValue, 0, out, 0, 3);
            return;
         }

         if (this.times == null || this.values == null || this.times.length == 0) {
            out[0] = out[1] = out[2] = 0.0F;
            return;
         }

         int count = this.times.length;
         if (count == 1) {
            System.arraycopy(this.values[0], 0, out, 0, 3);
            return;
         }

         float span = length > 0.0F ? length : this.times[count - 1];
         if (span <= 0.0F) {
            System.arraycopy(this.values[0], 0, out, 0, 3);
            return;
         }

         float t = time;
         if (this.loop) {
            t = t % span;
            if (t < 0.0F) {
               t += span;
            }
         } else {
            if (t <= this.times[0]) {
               System.arraycopy(this.values[0], 0, out, 0, 3);
               return;
            }

            if (t >= this.times[count - 1]) {
               System.arraycopy(this.values[count - 1], 0, out, 0, 3);
               return;
            }
         }

         int segment = -1;
         for (int i = 0; i < count - 1; i++) {
            if (t >= this.times[i] && t <= this.times[i + 1]) {
               segment = i;
               break;
            }
         }

         if (segment < 0) {
            if (!this.loop) {
               System.arraycopy(this.values[count - 1], 0, out, 0, 3);
               return;
            }

            // 循环动画里 t 落在关键帧范围之外：落在末尾之后用「尾帧 → 首帧」，落在开头之前用「尾帧 → 首帧」的另一侧。
            if (t < this.times[0]) {
               segment = -1;
            } else if (t >= this.times[count - 1]) {
               segment = count - 1;
            } else {
               segment = 0;
            }
         }

         float t1 = this.keyTime(segment, span);
         float t2 = this.keyTime(segment + 1, span);
         float[] p1 = this.keyValue(segment);
         float[] p2 = this.keyValue(segment + 1);
         float delta = t2 - t1;
         float u = delta <= 1.0E-6F ? 0.0F : (t - t1) / delta;
         int mode = this.modes == null || this.modes.length == 0
            ? MODE_LINEAR
            : this.modes[this.loop ? Math.floorMod(segment, count) : Math.max(0, Math.min(this.modes.length - 1, segment))];

         if (mode == MODE_STEP) {
            System.arraycopy(p1, 0, out, 0, 3);
            return;
         }

         if (mode == MODE_CATMULLROM) {
            // 用前后各一个关键帧算切线，得到平滑的 Catmull-Rom 曲线。
            float[] p0 = this.keyValue(segment - 1);
            float[] p3 = this.keyValue(segment + 2);
            float t0 = this.keyTime(segment - 1, span);
            float t3 = this.keyTime(segment + 2, span);
            float u2 = u * u;
            float u3 = u2 * u;
            float h00 = 2.0F * u3 - 3.0F * u2 + 1.0F;
            float h10 = u3 - 2.0F * u2 + u;
            float h01 = -2.0F * u3 + 3.0F * u2;
            float h11 = u3 - u2;

            for (int axis = 0; axis < 3; axis++) {
               float m1 = t2 - t0 > 1.0E-6F ? delta * (p2[axis] - p0[axis]) / (t2 - t0) : p2[axis] - p1[axis];
               float m2 = t3 - t1 > 1.0E-6F ? delta * (p3[axis] - p1[axis]) / (t3 - t1) : p2[axis] - p1[axis];
               out[axis] = h00 * p1[axis] + h10 * m1 + h01 * p2[axis] + h11 * m2;
            }

            return;
         }

         out[0] = p1[0] + (p2[0] - p1[0]) * u;
         out[1] = p1[1] + (p2[1] - p1[1]) * u;
         out[2] = p1[2] + (p2[2] - p1[2]) * u;
      }

      private float keyTime(int index, float span) {
         int count = this.times.length;
         if (!this.loop) {
            return this.times[Math.max(0, Math.min(count - 1, index))];
         }

         return this.times[Math.floorMod(index, count)] + (float)Math.floorDiv(index, count) * span;
      }

      private float[] keyValue(int index) {
         int count = this.values.length;
         int i = this.loop ? Math.floorMod(index, count) : Math.max(0, Math.min(count - 1, index));
         return this.values[i];
      }
   }

   private record Key(float time, float[] value, int mode) {
   }
}
