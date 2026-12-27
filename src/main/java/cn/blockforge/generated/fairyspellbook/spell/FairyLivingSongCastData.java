package cn.blockforge.generated.fairyspellbook.spell;

import io.redspace.ironsspellbooks.api.spells.ICastDataSerializable;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;

/** 「生灵颂歌」重施（第二段取消施法）时携带的数据：记录正在歌唱的妖精。 */
public class FairyLivingSongCastData implements ICastDataSerializable {
   private final Set<UUID> fairies = new HashSet<>();

   public void addFairy(UUID uuid) {
      this.fairies.add(uuid);
   }

   public Set<UUID> getFairies() {
      return this.fairies;
   }

   @Override
   public void reset() {
      this.fairies.clear();
   }

   @Override
   public void writeToBuffer(FriendlyByteBuf buffer) {
      buffer.writeVarInt(this.fairies.size());

      for (UUID uuid : this.fairies) {
         buffer.writeUUID(uuid);
      }
   }

   @Override
   public void readFromBuffer(FriendlyByteBuf buffer) {
      this.fairies.clear();
      int size = buffer.readVarInt();

      for (int i = 0; i < size; i++) {
         this.fairies.add(buffer.readUUID());
      }
   }

   @Override
   public CompoundTag serializeNBT(HolderLookup.Provider registries) {
      CompoundTag tag = new CompoundTag();
      ListTag list = new ListTag();

      for (UUID uuid : this.fairies) {
         CompoundTag entry = new CompoundTag();
         entry.putUUID("Id", uuid);
         list.add(entry);
      }

      tag.put("Fairies", list);
      return tag;
   }

   @Override
   public void deserializeNBT(HolderLookup.Provider registries, CompoundTag tag) {
      this.fairies.clear();
      ListTag list = tag.getList("Fairies", Tag.TAG_COMPOUND);

      for (int i = 0; i < list.size(); i++) {
         this.fairies.add(list.getCompound(i).getUUID("Id"));
      }
   }
}
