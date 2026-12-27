package cn.blockforge.generated.fairyspellbook.data;

import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** 物品栏里鼠标悬停在妖精之匣上时显示的预览框数据（只带纯数据，客户端渲染时再算当前血量）。 */
public record FairyBoxPreview(List<CompoundTag> entries) implements TooltipComponent {
   public FairyBoxPreview {
      entries = List.copyOf(entries);
   }
}
