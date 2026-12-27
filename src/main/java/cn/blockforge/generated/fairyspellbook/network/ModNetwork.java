package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public final class ModNetwork {
   private ModNetwork() {
   }

   static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
      return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, name));
   }

   public static void register(RegisterPayloadHandlersEvent event) {
      var registrar = event.registrar("1");
      registrar.playToServer(SlotModePacket.TYPE, SlotModePacket.STREAM_CODEC, SlotModePacket::handle);
      registrar.playToServer(FairySettingPacket.TYPE, FairySettingPacket.STREAM_CODEC, FairySettingPacket::handle);
      registrar.playToServer(FairyNamePacket.TYPE, FairyNamePacket.STREAM_CODEC, FairyNamePacket::handle);
      registrar.playToServer(FairyBoxMovePacket.TYPE, FairyBoxMovePacket.STREAM_CODEC, FairyBoxMovePacket::handle);
      registrar.playToServer(FairyBoxOpenPacket.TYPE, FairyBoxOpenPacket.STREAM_CODEC, FairyBoxOpenPacket::handle);
      registrar.playToClient(SongMusicPacket.TYPE, SongMusicPacket.STREAM_CODEC, SongMusicPacket::handle);
      registrar.playToClient(CirnoVoicePacket.TYPE, CirnoVoicePacket.STREAM_CODEC, CirnoVoicePacket::handle);
   }
}
