package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.client.CirnoVoicePlayback;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.PacketDistributor;

public record CirnoVoicePacket(UUID cirnoId, ResourceLocation soundId, Vec3 position, float volume) {
   public static void send(ServerLevel level, CirnoEntity cirno, SoundEvent voice, float volume) {
      Vec3 position = cirno.position();
      CirnoVoicePacket packet = new CirnoVoicePacket(cirno.getUUID(), voice.getLocation(), position, volume);
      ModNetwork.CHANNEL.send(PacketDistributor.NEAR.with(() -> new PacketDistributor.TargetPoint(
         position.x, position.y, position.z, voice.getRange(volume), level.dimension()
      )), packet);
   }

   public static void encode(CirnoVoicePacket packet, FriendlyByteBuf buffer) {
      buffer.writeUUID(packet.cirnoId());
      buffer.writeResourceLocation(packet.soundId());
      buffer.writeDouble(packet.position().x);
      buffer.writeDouble(packet.position().y);
      buffer.writeDouble(packet.position().z);
      buffer.writeFloat(packet.volume());
   }

   public static CirnoVoicePacket decode(FriendlyByteBuf buffer) {
      UUID cirnoId = buffer.readUUID();
      ResourceLocation soundId = buffer.readResourceLocation();
      Vec3 position = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      return new CirnoVoicePacket(cirnoId, soundId, position, buffer.readFloat());
   }

   public static void handle(CirnoVoicePacket packet, Supplier<Context> context) {
      DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> CirnoVoicePlayback.play(packet));
      context.get().setPacketHandled(true);
   }
}
