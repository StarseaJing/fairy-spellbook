package cn.blockforge.generated.fairyspellbook.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 客户端播放「生灵颂歌」的音乐 fairy_sing01.ogg：
 * 歌在唱的时候把游戏原本的背景音乐压掉（每 tick 调一次 stopPlaying），歌唱结束时停掉这首音乐。
 */
@EventBusSubscriber(modid = "fairy_spellbook", value = Dist.CLIENT)
public final class FairySongMusic {
   private static final ResourceLocation SOUND_ID = ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "fairy_sing01");
   private static final SoundEvent SOUND = SoundEvent.createVariableRangeEvent(SOUND_ID);
   private static boolean active;
   private static SongSoundInstance current;

   private FairySongMusic() {
   }

   public static void onPacket(boolean start) {
      if (start) {
         startMusic();
      } else {
         stopMusic();
      }
   }

   private static void startMusic() {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null || minecraft.getSoundManager() == null) {
         return;
      }

      stopMusic();
      active = true;
      current = new SongSoundInstance();
      minecraft.getSoundManager().play(current);
   }

   private static void stopMusic() {
      active = false;
      if (current != null) {
         Minecraft minecraft = Minecraft.getInstance();
         if (minecraft != null && minecraft.getSoundManager() != null) {
            minecraft.getSoundManager().stop(current);
         }

         current = null;
      }
   }

   @SubscribeEvent
   public static void onClientTick(ClientTickEvent.Post event) {
      Minecraft minecraft = Minecraft.getInstance();
      if (minecraft == null) {
         return;
      }

      if (minecraft.level == null || minecraft.player == null) {
         if (active) {
            stopMusic();
         }

         return;
      }

      if (active && minecraft.getMusicManager() != null) {
         // 覆盖游戏原本的背景音乐。
         minecraft.getMusicManager().stopPlaying();
      }
   }

   private static final class SongSoundInstance extends AbstractSoundInstance {
      private SongSoundInstance() {
         super(SOUND, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
         this.volume = 1.0F;
         this.pitch = 1.0F;
         this.relative = true;
         this.attenuation = SoundInstance.Attenuation.NONE;
         this.looping = false;
      }

      @Override
      public boolean canPlaySound() {
         return true;
      }

      @Override
      public boolean canStartSilent() {
         return true;
      }
   }
}
