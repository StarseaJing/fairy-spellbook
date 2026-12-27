package cn.blockforge.generated.fairyspellbook.event;

import cn.blockforge.generated.fairyspellbook.spell.FairyLivingSongManager;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 「生灵颂歌」的服务端事件：每个 tick 推进歌唱效果，玩家退出/死亡时结束歌唱。 */
@EventBusSubscriber(modid = "fairy_spellbook")
public final class FairySongEvents {
   private FairySongEvents() {
   }

   @SubscribeEvent
   public static void onPlayerTick(PlayerTickEvent.Post event) {
      if (event.getEntity() instanceof ServerPlayer serverPlayer) {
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
