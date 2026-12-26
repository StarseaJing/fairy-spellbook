package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;

public record FairySettingPacket(int setting, int value) {
   public static final int SETTING_WANDER_RADIUS = 0;
   public static final int SETTING_AUTO_ATTACK = 1;
   public static final int SETTING_BARRAGE_ATTACK = 2;

   public static void encode(FairySettingPacket packet, FriendlyByteBuf buffer) {
      buffer.writeByte(packet.setting());
      buffer.writeVarInt(packet.value());
   }

   public static FairySettingPacket decode(FriendlyByteBuf buffer) {
      return new FairySettingPacket(buffer.readUnsignedByte(), buffer.readVarInt());
   }

   public static void handle(FairySettingPacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> {
         ServerPlayer player = ctx.getSender();
         if (player != null && player.containerMenu instanceof FairySpellMenu menu) {
            if (packet.setting() == 0) {
               menu.applyWanderRadiusFromClient(player, packet.value());
            } else if (packet.setting() == 1) {
               menu.applyAutoAttackFromClient(player, packet.value() != 0);
            } else if (packet.setting() == 2) {
               menu.applyBarrageAttackFromClient(player, packet.value() != 0);
            }
         }
      });
      ctx.setPacketHandled(true);
   }
}
