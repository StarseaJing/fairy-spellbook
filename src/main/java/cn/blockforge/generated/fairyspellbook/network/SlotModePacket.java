package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SlotModePacket(int slot, int mode) implements CustomPacketPayload {
   public static final Type<SlotModePacket> TYPE = ModNetwork.type("slot_mode");
   public static final StreamCodec<FriendlyByteBuf, SlotModePacket> STREAM_CODEC =
      StreamCodec.ofMember(SlotModePacket::write, SlotModePacket::decode);

   @Override
   public Type<SlotModePacket> type() {
      return TYPE;
   }

   private void write(FriendlyByteBuf buffer) {
      buffer.writeByte(slot());
      buffer.writeByte(mode());
   }

   public static SlotModePacket decode(FriendlyByteBuf buffer) {
      return new SlotModePacket(buffer.readUnsignedByte(), buffer.readUnsignedByte());
   }

   public static void handle(SlotModePacket packet, IPayloadContext context) {
      if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof FairySpellMenu menu) {
         menu.applyModeFromClient(player, packet.slot(), packet.mode());
      }
   }
}
