package cn.blockforge.generated.fairyspellbook.item;

import cn.blockforge.generated.fairyspellbook.client.FairyBoxScreen;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxPreview;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/**
 * 妖精之匣：最多装 4 只驯服的女仆妖精。
 * 右键驯服的妖精把她收进来；右键空气打开匣子界面；匣子里有妖精时右键方块，放出排在最前面的一只。
 */
public class FairyBoxItem extends Item {
   public FairyBoxItem(Item.Properties properties) {
      super(properties);
   }

   @Override
   public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
      ItemStack stack = player.getItemInHand(hand);
      if (level.isClientSide) {
         DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FairyBoxScreen.open(hand));
      }

      return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
   }

   @Override
   public InteractionResult useOn(UseOnContext context) {
      Level level = context.getLevel();
      Player player = context.getPlayer();
      ItemStack stack = context.getItemInHand();
      if (player == null || !(stack.getItem() instanceof FairyBoxItem)) {
         return InteractionResult.PASS;
      }

      if (FairyBoxData.isEmpty(stack)) {
         if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> FairyBoxScreen.open(context.getHand()));
         }

         return InteractionResult.sidedSuccess(level.isClientSide);
      }

      if (level instanceof ServerLevel serverLevel) {
         BlockPos clickedPos = context.getClickedPos();
         Direction face = context.getClickedFace();
         BlockPos spawnPos = clickedPos.relative(face);
         if (!serverLevel.getBlockState(spawnPos).getCollisionShape(serverLevel, spawnPos).isEmpty()) {
            spawnPos = clickedPos.above();
         }

         Vec3 pos = new Vec3(spawnPos.getX() + 0.5, spawnPos.getY() + 0.2, spawnPos.getZ() + 0.5);
         TamableFairyEntity fairy = FairyBoxData.releaseFirst(stack, serverLevel, pos, player.getYRot());
         if (fairy != null) {
            serverLevel.sendParticles(ParticleTypes.HEART, pos.x, pos.y + 0.9, pos.z, 8, 0.3, 0.3, 0.3, 0.02);
            serverLevel.playSound(
               null,
               pos.x,
               pos.y,
               pos.z,
               SoundEvents.PLAYER_SPLASH,
               SoundSource.NEUTRAL,
               1.0F,
               0.9F + serverLevel.random.nextFloat() * 0.1F
            );
            player.displayClientMessage(
               Component.translatable("message.fairy_spellbook.box_released", fairy.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE),
               true
            );
            FairyBoxData.syncHeld(player, stack, context.getHand());
         } else {
            player.displayClientMessage(Component.translatable("message.fairy_spellbook.box_release_failed").withStyle(ChatFormatting.RED), true);
         }
      }

      return InteractionResult.sidedSuccess(level.isClientSide);
   }

   @Override
   public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
      int count = FairyBoxData.size(stack);
      tooltip.add(
         Component.translatable("tooltip.fairy_spellbook.fairy_box.count", count, FairyBoxData.MAX_FAIRIES).withStyle(ChatFormatting.GRAY)
      );
      if (count <= 0) {
         tooltip.add(Component.translatable("tooltip.fairy_spellbook.fairy_box.empty").withStyle(ChatFormatting.DARK_GRAY));
      }

      tooltip.add(Component.translatable("tooltip.fairy_spellbook.fairy_box.hint1").withStyle(ChatFormatting.DARK_GRAY));
      tooltip.add(Component.translatable("tooltip.fairy_spellbook.fairy_box.hint2").withStyle(ChatFormatting.DARK_GRAY));
   }

   @Override
   public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
      List<FairyBoxPreview.Row> rows = new ArrayList<>();
      for (var entry : FairyBoxData.snapshot(stack)) {
         rows.add(
            new FairyBoxPreview.Row(
               FairyBoxData.name(entry),
               FairyBoxData.hasCustomName(entry),
               FairyBoxData.baseHealth(entry),
               FairyBoxData.maxHealth(entry),
               FairyBoxData.storedAt(entry),
               FairyBoxData.armorForDisplay(entry),
               FairyBoxData.hands(entry)
            )
         );
      }

      return rows.isEmpty() ? Optional.empty() : Optional.of(new FairyBoxPreview(rows));
   }
}
