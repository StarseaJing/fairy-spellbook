package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FairySettingPacket(int setting, int value) implements CustomPacketPayload {
   public static final Type<FairySettingPacket> TYPE = ModNetwork.type("fairy_setting");
   public static final StreamCodec<FriendlyByteBuf, FairySettingPacket> STREAM_CODEC =
      StreamCodec.ofMember(FairySettingPacket::write, FairySettingPacket::decode);

   @Override
   public Type<FairySettingPacket> type() {
      return TYPE;
   }

   public static final int SETTING_WANDER_RADIUS = 0;
   public static final int SETTING_AUTO_ATTACK = 1;
   public static final int SETTING_BARRAGE_ATTACK = 2;

   private void write(FriendlyByteBuf buffer) {
      buffer.writeByte(setting());
      buffer.writeVarInt(value());
   }

   public static FairySettingPacket decode(FriendlyByteBuf buffer) {
      return new FairySettingPacket(buffer.readUnsignedByte(), buffer.readVarInt());
   }

   public static void handle(FairySettingPacket packet, IPayloadContext context) {
      if (context.player() instanceof ServerPlayer player && player.containerMenu instanceof FairySpellMenu menu) {
         if (packet.setting() == 0) {
            menu.applyWanderRadiusFromClient(player, packet.value());
         } else if (packet.setting() == 1) {
            menu.applyAutoAttackFromClient(player, packet.value() != 0);
         } else if (packet.setting() == 2) {
            menu.applyBarrageAttackFromClient(player, packet.value() != 0);
         }
      }
   }
}
