package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent.Context;

/** 妖精之匣界面里调整妖精顺序：index 位置的妖精往上（-1）或往下（+1）挪一格。 */
public record FairyBoxMovePacket(int hand, int index, int direction) {
   public static void encode(FairyBoxMovePacket packet, FriendlyByteBuf buffer) {
      buffer.writeByte(packet.hand());
      buffer.writeByte(packet.index());
      buffer.writeByte(packet.direction() < 0 ? 0 : 1);
   }

   public static FairyBoxMovePacket decode(FriendlyByteBuf buffer) {
      int hand = buffer.readUnsignedByte();
      int index = buffer.readUnsignedByte();
      int direction = buffer.readUnsignedByte() == 0 ? -1 : 1;
      return new FairyBoxMovePacket(hand, index, direction);
   }

   public static void handle(FairyBoxMovePacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> {
         ServerPlayer player = ctx.getSender();
         if (player != null) {
            InteractionHand hand = packet.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof FairyBoxItem && FairyBoxData.moveEntry(stack, packet.index(), packet.direction())) {
               FairyBoxData.syncHeld(player, stack, hand);
            }
         }
      });
      ctx.setPacketHandled(true);
   }
}
