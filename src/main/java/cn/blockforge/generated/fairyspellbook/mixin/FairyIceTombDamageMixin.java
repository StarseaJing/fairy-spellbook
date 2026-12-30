package cn.blockforge.generated.fairyspellbook.mixin;

import cn.blockforge.generated.fairyspellbook.effect.FairyIceTomb;
import io.redspace.ironsspellbooks.player.ServerPlayerEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Group;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = ServerPlayerEvents.class, remap = false)
abstract class FairyIceTombDamageMixin {
   // 铁魔法会把骑乘冰壳的生物受到的伤害转给冰壳。完美冻结允许伤害继续结算到生物本身。
   @Group(name = "fairySpellbook$iceTombVehicle", min = 1, max = 1)
   @Redirect(method = "onLivingIncomingDamage", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/entity/LivingEntity;getVehicle()Lnet/minecraft/world/entity/Entity;"), require = 0)
   private static Entity fairySpellbook$allowPassengerDamage(LivingEntity target) {
      Entity vehicle = target.getVehicle();
      return FairyIceTomb.allowsPassengerDamage(vehicle) ? null : vehicle;
   }

   @Group(name = "fairySpellbook$iceTombVehicle", min = 1, max = 1)
   @Redirect(method = "onLivingIncomingDamage", at = @At(value = "INVOKE",
      target = "Lnet/minecraft/world/entity/LivingEntity;m_20202_()Lnet/minecraft/world/entity/Entity;"), require = 0)
   private static Entity fairySpellbook$allowPassengerDamageSrg(LivingEntity target) {
      Entity vehicle = target.getVehicle();
      return FairyIceTomb.allowsPassengerDamage(vehicle) ? null : vehicle;
   }
}
