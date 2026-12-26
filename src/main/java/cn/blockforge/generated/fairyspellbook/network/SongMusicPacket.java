package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.client.FairySongMusic;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;

/** 服务端通知客户端开始/停止播放「生灵颂歌」的音乐（同时压掉游戏原本的背景音乐）。 */
public record SongMusicPacket(boolean start) {
   public static void encode(SongMusicPacket packet, FriendlyByteBuf buffer) {
      buffer.writeBoolean(packet.start());
   }

   public static SongMusicPacket decode(FriendlyByteBuf buffer) {
      return new SongMusicPacket(buffer.readBoolean());
   }

   public static void handle(SongMusicPacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FairySongMusic.onPacket(packet.start())));
      ctx.setPacketHandled(true);
   }
}
