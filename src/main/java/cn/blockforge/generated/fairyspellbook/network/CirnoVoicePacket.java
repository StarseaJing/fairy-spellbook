package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.client.CirnoVoicePlayback;
import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import java.util.UUID;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.PacketDistributor;

public record CirnoVoicePacket(UUID cirnoId, ResourceLocation soundId, Vec3 position, float volume) implements CustomPacketPayload {
   public static final Type<CirnoVoicePacket> TYPE = ModNetwork.type("cirno_voice");
   public static final StreamCodec<FriendlyByteBuf, CirnoVoicePacket> STREAM_CODEC =
      StreamCodec.ofMember(CirnoVoicePacket::write, CirnoVoicePacket::decode);

   @Override
   public Type<CirnoVoicePacket> type() {
      return TYPE;
   }

   public static void send(ServerLevel level, CirnoEntity cirno, SoundEvent voice, float volume) {
      Vec3 position = cirno.position();
      CirnoVoicePacket packet = new CirnoVoicePacket(cirno.getUUID(), voice.getLocation(), position, volume);
      PacketDistributor.sendToPlayersNear(level, null, position.x, position.y, position.z, voice.getRange(volume), packet);
   }

   private void write(FriendlyByteBuf buffer) {
      buffer.writeUUID(cirnoId());
      buffer.writeResourceLocation(soundId());
      buffer.writeDouble(position().x);
      buffer.writeDouble(position().y);
      buffer.writeDouble(position().z);
      buffer.writeFloat(volume());
   }

   public static CirnoVoicePacket decode(FriendlyByteBuf buffer) {
      UUID cirnoId = buffer.readUUID();
      ResourceLocation soundId = buffer.readResourceLocation();
      Vec3 position = new Vec3(buffer.readDouble(), buffer.readDouble(), buffer.readDouble());
      return new CirnoVoicePacket(cirnoId, soundId, position, buffer.readFloat());
   }

   public static void handle(CirnoVoicePacket packet, IPayloadContext context) {
      CirnoVoicePlayback.play(packet);
   }
}
