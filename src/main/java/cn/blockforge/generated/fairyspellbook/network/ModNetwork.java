package cn.blockforge.generated.fairyspellbook.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
   private static final String PROTOCOL = "2";
   public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
      ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "main"), () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals
   );
   private static boolean registered;

   private ModNetwork() {
   }

   public static void register() {
      if (!registered) {
         registered = true;
         CHANNEL.messageBuilder(SlotModePacket.class, 0, NetworkDirection.PLAY_TO_SERVER)
            .encoder(SlotModePacket::encode)
            .decoder(SlotModePacket::decode)
            .consumerMainThread(SlotModePacket::handle)
            .add();
         CHANNEL.messageBuilder(FairySettingPacket.class, 1, NetworkDirection.PLAY_TO_SERVER)
            .encoder(FairySettingPacket::encode)
            .decoder(FairySettingPacket::decode)
            .consumerMainThread(FairySettingPacket::handle)
            .add();
         CHANNEL.messageBuilder(FairyNamePacket.class, 2, NetworkDirection.PLAY_TO_SERVER)
            .encoder(FairyNamePacket::encode)
            .decoder(FairyNamePacket::decode)
            .consumerMainThread(FairyNamePacket::handle)
            .add();
         CHANNEL.messageBuilder(FairyBoxMovePacket.class, 3, NetworkDirection.PLAY_TO_SERVER)
            .encoder(FairyBoxMovePacket::encode)
            .decoder(FairyBoxMovePacket::decode)
            .consumerMainThread(FairyBoxMovePacket::handle)
            .add();
         CHANNEL.messageBuilder(FairyBoxOpenPacket.class, 5, NetworkDirection.PLAY_TO_SERVER)
            .encoder(FairyBoxOpenPacket::encode)
            .decoder(FairyBoxOpenPacket::decode)
            .consumerMainThread(FairyBoxOpenPacket::handle)
            .add();
         CHANNEL.messageBuilder(SongMusicPacket.class, 4, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(SongMusicPacket::encode)
            .decoder(SongMusicPacket::decode)
            .consumerMainThread(SongMusicPacket::handle)
            .add();
         CHANNEL.messageBuilder(CirnoVoicePacket.class, 6, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(CirnoVoicePacket::encode)
            .decoder(CirnoVoicePacket::decode)
            .consumerMainThread(CirnoVoicePacket::handle)
            .add();
      }
   }
}
