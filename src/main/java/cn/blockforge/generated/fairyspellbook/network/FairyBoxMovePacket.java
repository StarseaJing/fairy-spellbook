package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 妖精之匣界面里调整妖精顺序：index 位置的妖精往上（-1）或往下（+1）挪一格。 */
public record FairyBoxMovePacket(int hand, int index, int direction) implements CustomPacketPayload {
   public static final Type<FairyBoxMovePacket> TYPE = ModNetwork.type("fairy_box_move");
   public static final StreamCodec<FriendlyByteBuf, FairyBoxMovePacket> STREAM_CODEC =
      StreamCodec.ofMember(FairyBoxMovePacket::write, FairyBoxMovePacket::decode);

   @Override
   public Type<FairyBoxMovePacket> type() {
      return TYPE;
   }

   private void write(FriendlyByteBuf buffer) {
      buffer.writeByte(hand());
      buffer.writeByte(index());
      buffer.writeByte(direction() < 0 ? 0 : 1);
   }

   public static FairyBoxMovePacket decode(FriendlyByteBuf buffer) {
      int hand = buffer.readUnsignedByte();
      int index = buffer.readUnsignedByte();
      int direction = buffer.readUnsignedByte() == 0 ? -1 : 1;
      return new FairyBoxMovePacket(hand, index, direction);
   }

   public static void handle(FairyBoxMovePacket packet, IPayloadContext context) {
      if (context.player() instanceof ServerPlayer player) {
         InteractionHand hand = packet.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
         ItemStack stack = player.getItemInHand(hand);
         if (stack.getItem() instanceof FairyBoxItem && FairyBoxData.moveEntry(stack, packet.index(), packet.direction())) {
            FairyBoxData.syncHeld(player, stack, hand);
         }
      }
   }
}
