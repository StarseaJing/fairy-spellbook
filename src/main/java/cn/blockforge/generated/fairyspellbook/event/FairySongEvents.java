package cn.blockforge.generated.fairyspellbook.event;

import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.event.TickEvent.PlayerTickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

/** 「生灵颂歌」的服务端事件：每个 tick 推进歌唱效果，玩家退出/死亡时结束歌唱。 */
@EventBusSubscriber(modid = "fairy_spellbook", bus = EventBusSubscriber.Bus.FORGE)
public final class FairySongEvents {
   private FairySongEvents() {
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent event) {
      if (event.phase == Phase.END && event.player instanceof ServerPlayer serverPlayer) {
         FairyLivingSongManager.tick(serverPlayer);
      }
   }

   @SubscribeEvent
   public static void onPlayerLogout(PlayerLoggedOutEvent event) {
      if (event.getEntity() instanceof ServerPlayer serverPlayer) {
         FairyLivingSongManager.stopSong(serverPlayer, true);
      }
   }

   @SubscribeEvent
   public static void onLivingDeath(LivingDeathEvent event) {
      if (event.getEntity() instanceof ServerPlayer serverPlayer) {
         FairyLivingSongManager.stopSong(serverPlayer, true);
      }
   }
}
