package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;

public record SlotModePacket(int slot, int mode) {
   public static void encode(SlotModePacket packet, FriendlyByteBuf buffer) {
      buffer.writeByte(packet.slot());
      buffer.writeByte(packet.mode());
   }

   public static SlotModePacket decode(FriendlyByteBuf buffer) {
      return new SlotModePacket(buffer.readUnsignedByte(), buffer.readUnsignedByte());
   }

   public static void handle(SlotModePacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> {
         ServerPlayer player = ctx.getSender();
         if (player != null && player.containerMenu instanceof FairySpellMenu menu) {
            menu.applyModeFromClient(player, packet.slot(), packet.mode());
         }
      });
      ctx.setPacketHandled(true);
   }
}
