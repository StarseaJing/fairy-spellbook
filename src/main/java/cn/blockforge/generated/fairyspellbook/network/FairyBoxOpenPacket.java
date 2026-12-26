package cn.blockforge.generated.fairyspellbook.network;

import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyHelper;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.item.FairyBoxItem;
import cn.blockforge.generated.fairyspellbook.menu.FairySpellMenu;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.NetworkHooks;

/** 妖精之匣界面里点击某只妖精：直接在匣子中打开她的女仆妖精界面。 */
public record FairyBoxOpenPacket(int hand, int index) {
   public static void encode(FairyBoxOpenPacket packet, FriendlyByteBuf buffer) {
      buffer.writeByte(packet.hand());
      buffer.writeByte(packet.index());
   }

   public static FairyBoxOpenPacket decode(FriendlyByteBuf buffer) {
      return new FairyBoxOpenPacket(buffer.readUnsignedByte(), buffer.readUnsignedByte());
   }

   public static void handle(FairyBoxOpenPacket packet, Supplier<Context> context) {
      Context ctx = context.get();
      ctx.enqueueWork(() -> {
         ServerPlayer player = ctx.getSender();
         if (player == null) {
            return;
         }

         InteractionHand hand = packet.hand() == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
         ItemStack box = player.getItemInHand(hand);
         if (!(box.getItem() instanceof FairyBoxItem)) {
            return;
         }

         List<CompoundTag> entries = FairyBoxData.snapshot(box);
         if (packet.index() < 0 || packet.index() >= entries.size()) {
            return;
         }

         TamableFairyEntity fairy = FairyBoxData.createFairy(entries.get(packet.index()), player.level());
         if (fairy == null) {
            return;
         }

         if (!FairyHelper.isOwner(fairy, player)) {
            fairy.discard();
            return;
         }

         // 临时妖精没有加入世界，放到玩家脚边即可，界面里只读写她的数据。
         fairy.setPos(player.getX(), player.getY(), player.getZ());
         NetworkHooks.openScreen(
            player,
            new SimpleMenuProvider(
               (windowId, inventory, p) -> new FairySpellMenu(windowId, inventory, fairy, hand), fairy.getDisplayName()
            ),
            buffer -> {
               // -2 表示这只妖精在妖精之匣里：客户端用匣子物品的 NBT 造一只临时妖精来显示槽位里的物品。
               buffer.writeVarInt(-2);
               buffer.writeByte(packet.hand());
               buffer.writeByte(packet.index());

               for (int slot = 0; slot < 6; slot++) {
                  buffer.writeByte(fairy.getFairyState().getSlotMode(slot));
               }

               buffer.writeVarInt(fairy.getFairyState().getWanderRadius());
               buffer.writeByte(fairy.getFairyState().isAutoAttackEnabled() ? 1 : 0);
               buffer.writeByte(fairy.getFairyState().isBarrageAttackEnabled() ? 1 : 0);
               buffer.writeUtf(FairySpellMenu.nameFromState(fairy), 32);
            }
         );
      });
      ctx.setPacketHandled(true);
   }
}
