package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.client.FairySongMusic;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** 服务端通知客户端开始/停止播放「生灵颂歌」的音乐（同时压掉游戏原本的背景音乐）。 */
public record SongMusicPacket(boolean start) implements CustomPacketPayload {
   public static final Type<SongMusicPacket> TYPE = ModNetwork.type("song_music");
   public static final StreamCodec<FriendlyByteBuf, SongMusicPacket> STREAM_CODEC =
      StreamCodec.ofMember(SongMusicPacket::write, SongMusicPacket::decode);

   @Override
   public Type<SongMusicPacket> type() {
      return TYPE;
   }

   private void write(FriendlyByteBuf buffer) {
      buffer.writeBoolean(start());
   }

   public static SongMusicPacket decode(FriendlyByteBuf buffer) {
      return new SongMusicPacket(buffer.readBoolean());
   }

   public static void handle(SongMusicPacket packet, IPayloadContext context) {
      FairySongMusic.onPacket(packet.start());
   }
}
