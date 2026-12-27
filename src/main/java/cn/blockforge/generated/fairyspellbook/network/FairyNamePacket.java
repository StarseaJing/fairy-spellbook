package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FairyNamePacket(String name) implements CustomPacketPayload {
   public static final Type<FairyNamePacket> TYPE = ModNetwork.type("fairy_name");
   public static final StreamCodec<FriendlyByteBuf, FairyNamePacket> STREAM_CODEC =
      StreamCodec.ofMember(FairyNamePacket::write, FairyNamePacket::decode);

   @Override
   public Type<FairyNamePacket> type() {
      return TYPE;
   }

   private void write(FriendlyByteBuf buffer) {
      buffer.writeUtf(name() == null ? "" : name(), 32);
   }

   public static FairyNamePacket decode(FriendlyByteBuf buffer) {
      return new FairyNamePacket(buffer.readUtf(32));
   }

   public static void handle(FairyNamePacket packet, IPayloadContext context) {
      if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof FairySpellMenu menu) {
         menu.applyNameFromClient(player, packet.name());
      }
   }
}
