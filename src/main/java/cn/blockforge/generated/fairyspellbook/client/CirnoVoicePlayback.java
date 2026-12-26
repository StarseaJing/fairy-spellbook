package cn.blockforge.generated.fairyspellbook.client;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.network.CirnoVoicePacket;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.registries.ForgeRegistries;

@EventBusSubscriber(modid = FairySpellbook.MOD_ID, value = Dist.CLIENT)
public final class CirnoVoicePlayback {
   private static final Map<UUID, VoiceTrack> TRACKS = new HashMap<>();
   private static ClientLevel currentLevel;

   private CirnoVoicePlayback() {
   }

   public static void play(CirnoVoicePacket packet) {
      Minecraft minecraft = Minecraft.getInstance();
      syncLevel(minecraft);
      SoundEvent sound = ForgeRegistries.SOUND_EVENTS.getValue(packet.soundId());
      if (currentLevel == null || sound == null) {
         return;
      }

      SoundManager manager = minecraft.getSoundManager();
      VoiceTrack track = TRACKS.computeIfAbsent(packet.cirnoId(), id -> new VoiceTrack());
      boolean priority = sound == FairySpellbook.CIRNO_PERFECT_FREEZE_VOICE.get();
      if (priority) {
         track.stopAll(manager);
      } else if (track.priority != null && manager.isActive(track.priority)) {
         return;
      }

      Vec3 position = packet.position();
      SoundInstance instance = new SimpleSoundInstance(sound, SoundSource.NEUTRAL, packet.volume(), 1.0F,
         SoundInstance.createUnseededRandom(), position.x, position.y, position.z);
      if (priority) {
         track.priority = instance;
      } else {
         track.normal.add(instance);
      }
      manager.play(instance);
   }

   @SubscribeEvent
   public static void onClientTick(TickEvent.ClientTickEvent event) {
      if (event.phase == TickEvent.Phase.END) {
         Minecraft minecraft = Minecraft.getInstance();
         syncLevel(minecraft);
         SoundManager manager = minecraft.getSoundManager();
         TRACKS.values().removeIf(track -> track.isFinished(manager));
      }
   }

   private static void syncLevel(Minecraft minecraft) {
      if (currentLevel != minecraft.level) {
         SoundManager manager = minecraft.getSoundManager();
         TRACKS.values().forEach(track -> track.stopAll(manager));
         TRACKS.clear();
         currentLevel = minecraft.level;
      }
   }

   private static final class VoiceTrack {
      private final List<SoundInstance> normal = new ArrayList<>();
      private SoundInstance priority;

      private void stopAll(SoundManager manager) {
         this.normal.forEach(manager::stop);
         this.normal.clear();
         if (this.priority != null) {
            manager.stop(this.priority);
            this.priority = null;
         }
      }

      private boolean isFinished(SoundManager manager) {
         this.normal.removeIf(sound -> !manager.isActive(sound));
         if (this.priority != null && !manager.isActive(this.priority)) {
            this.priority = null;
         }
         return this.normal.isEmpty() && this.priority == null;
      }
   }
}
