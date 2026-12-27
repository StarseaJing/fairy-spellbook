package cn.blockforge.generated.fairyspellbook.data;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public final class FairyAdvancements {
   public static final ResourceLocation CIRNO_ENCOUNTER = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "cirno_encounter");
   public static final ResourceLocation FAIRY_CONTRACT = ResourceLocation.fromNamespaceAndPath(FairySpellbook.MOD_ID, "fairy_contract");

   private FairyAdvancements() {
   }

   public static void award(Player player, ResourceLocation id) {
      if (player instanceof ServerPlayer serverPlayer) {
         AdvancementHolder advancement = serverPlayer.server.getAdvancements().get(id);
         if (advancement != null) {
            serverPlayer.getAdvancements().award(advancement, "completed");
         }
      }
   }
}
