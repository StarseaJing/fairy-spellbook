package cn.blockforge.generated.fairyspellbook.ai;

import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

/** 一只妖精在跟随、游荡、战斗之间共用的开门记录。探路只检查形状，实际经过才动门。 */
public final class FairyDoorPassage {
   private record Opened(BlockPos pos, BlockState state, AABB passage, int tick) {}
   private final List<Opened> opened = new ArrayList<>(2);

   private static BlockSetType trapdoorType(BlockState state) {
      if (state.getBlock() instanceof net.minecraft.world.level.block.WeatheringCopperTrapDoorBlock
         || state.is(Blocks.WAXED_COPPER_TRAPDOOR) || state.is(Blocks.WAXED_EXPOSED_COPPER_TRAPDOOR)
         || state.is(Blocks.WAXED_WEATHERED_COPPER_TRAPDOOR) || state.is(Blocks.WAXED_OXIDIZED_COPPER_TRAPDOOR)) {
         return BlockSetType.COPPER;
      }
      if (state.is(Blocks.CHERRY_TRAPDOOR)) return BlockSetType.CHERRY;
      if (state.is(Blocks.BAMBOO_TRAPDOOR)) return BlockSetType.BAMBOO;
      if (state.is(Blocks.CRIMSON_TRAPDOOR)) return BlockSetType.CRIMSON;
      if (state.is(Blocks.WARPED_TRAPDOOR)) return BlockSetType.WARPED;
      return state.is(BlockTags.WOODEN_TRAPDOORS) ? BlockSetType.OAK : BlockSetType.IRON;
   }

   private static boolean canOpen(BlockState state) {
      boolean manual = DoorBlock.isWoodenDoor(state)
         || state.getBlock() instanceof TrapDoorBlock && trapdoorType(state).canOpenByHand();
      return manual && !state.getValue(BlockStateProperties.OPEN) && !state.getValue(BlockStateProperties.POWERED);
   }

   /** 保持原版的方块、实体碰撞检测，只对手动门检查其打开后的碰撞形状。 */
   static boolean passable(TamableFairyEntity fairy, AABB box) {
      Level level = fairy.level();
      if (!fairy.isTame()) return level.noCollision(fairy, box);
      var collisions = new BlockCollisions<>(level, fairy, box, false, (pos, shape) -> pos);
      while (collisions.hasNext()) {
         BlockPos pos = collisions.next();
         BlockState state = level.getBlockState(pos);
         if (!canOpen(state)) return false;
         // 有人站在活板门上时，探路就把它视为障碍，避免堵在门前或抽走脚下的支撑。
         if (state.getBlock() instanceof TrapDoorBlock && !level.getEntities(fairy, new AABB(pos).inflate(0.01),
            other -> other instanceof LivingEntity && !other.isSpectator()).isEmpty()) return false;
         var openShape = state.setValue(BlockStateProperties.OPEN, true).getCollisionShape(level, pos);
         if (Shapes.joinIsNotEmpty(openShape.move(pos.getX(), pos.getY(), pos.getZ()), Shapes.create(box), BooleanOp.AND)) {
            return false;
         }
      }
      return level.getEntityCollisions(fairy, box).isEmpty();
   }

   // 调用者已确认本刻的实际位移可行。只操作扫过的门，双层门一律从下半扇操作。
   boolean openForStep(TamableFairyEntity fairy, AABB box) {
      Level level = fairy.level();
      if (level.noCollision(fairy, box)) return true;
      if (!fairy.isTame() || !passable(fairy, box)) return false;
      var collisions = new BlockCollisions<>(level, fairy, box, false, (pos, shape) -> pos.immutable());
      while (collisions.hasNext()) {
         BlockPos pos = collisions.next();
         BlockState state = level.getBlockState(pos);
         if (!canOpen(state)) return false;
         boolean door = state.getBlock() instanceof DoorBlock;
         if (door && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) {
            pos = pos.below();
            state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock) || !canOpen(state)) return false;
         }
         AABB passage = new AABB(pos).expandTowards(0, door ? 1 : 0, 0).inflate(0.15);
         BlockState expected = state.setValue(BlockStateProperties.OPEN, true);
         setOpen(fairy, pos, state, true);
         if (level.getBlockState(pos) != expected) return false;
         opened.add(new Opened(pos, expected, passage, fairy.tickCount));
      }
      return level.noCollision(fairy, box);
   }

   public boolean crossing(TamableFairyEntity fairy) {
      for (Opened door : opened) {
         if (door.passage.intersects(fairy.getBoundingBox())) return true;
      }
      return false;
   }

   public void tick(TamableFairyEntity fairy) {
      if (opened.isEmpty()) return;
      Level level = fairy.level();
      for (int i = opened.size() - 1; i >= 0; i--) {
         Opened door = opened.get(i);
         int age = fairy.tickCount - door.tick;
         if (age < 6 || age % 3 != 0) continue;
         // 被玩家或红石改变、方块被替换或区块已卸载时，放弃这条记录。
         if (age > 120 || !level.hasChunkAt(door.pos) || level.getBlockState(door.pos) != door.state) {
            opened.remove(i);
            continue;
         }
         if (!level.getEntitiesOfClass(LivingEntity.class, door.passage, e -> !e.isSpectator()).isEmpty()) continue;
         if (!level.getEntitiesOfClass(TamableFairyEntity.class, door.passage.inflate(1.4),
            other -> other != fairy && other.getDeltaMovement().dot(door.passage.getCenter().subtract(other.position())) > 0.01).isEmpty()) continue;
         setOpen(fairy, door.pos, door.state, false);
         opened.remove(i);
      }
   }

   private static void setOpen(TamableFairyEntity fairy, BlockPos pos, BlockState state, boolean open) {
      Level level = fairy.level();
      if (state.getBlock() instanceof DoorBlock door) {
         door.setOpen(fairy, level, state, pos, open);
      } else {
         // 活板门没有公开的 setOpen。和原版一样保留朝向、上下半、含水状态以及方块事件。
         if (!level.setBlock(pos, state.setValue(TrapDoorBlock.OPEN, open), Block.UPDATE_CLIENTS)) return;
         if (state.getValue(TrapDoorBlock.WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
         }
         BlockSetType type = trapdoorType(state);
         level.playSound(null, pos, open ? type.trapdoorOpen() : type.trapdoorClose(),
            SoundSource.BLOCKS, 1.0F, 0.9F + level.random.nextFloat() * 0.1F);
         level.gameEvent(fairy, open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
      }
   }
}
