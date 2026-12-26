package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;

public record FairyNamePacket(String name) {
   public static void encode(FairyNamePacket packet, FriendlyByteBuf buffer) {
      buffer.writeUtf(packet.name() == null ? "" : packet.name(), 32);
   }

   public static FairyNamePacket decode(FriendlyByteBuf buffer) {
      return new FairyNamePacket(buffer.readUtf(32));
   }

   public static void handle(FairyNamePacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> {
         ServerPlayer player = ctx.getSender();
         if (player != null && player.containerMenu instanceof FairySpellMenu menu) {
            menu.applyNameFromClient(player, packet.name());
         }
      });
      ctx.setPacketHandled(true);
   }
}
