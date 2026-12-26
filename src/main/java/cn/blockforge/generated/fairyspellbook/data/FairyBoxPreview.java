package cn.blockforge.generated.fairyspellbook.data;

import java.util.List;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;

/** 物品栏里鼠标悬停在妖精之匣上时显示的预览框数据（只带纯数据，客户端渲染时再算当前血量）。 */
public final class FairyBoxPreview implements TooltipComponent {
   private final List<Row> rows;

   public FairyBoxPreview(List<Row> rows) {
      this.rows = List.copyOf(rows);
   }

   public List<Row> rows() {
      return this.rows;
   }

   public record Row(
      String name,
      boolean customName,
      float baseHealth,
      float maxHealth,
      long storedAt,
      ItemStack[] armor,
      ItemStack[] hands
   ) {
   }
}
