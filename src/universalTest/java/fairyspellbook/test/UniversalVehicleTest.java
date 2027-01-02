package fairyspellbook.test;

import java.util.List;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Plot;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalVehicleTest {
    @Test
    void tamedFairiesIgnoreAutomaticBoarding(@Plot.Size(24) Plot plot, @Bot.Name("VehicleOwner") Bot bot) {
        bot.moveTo(plot.dimension(), plot.at(4, 6, 4));
        bot.runOnServer(owner -> {
            var level = owner.serverLevel();
            var point = Vec3.atCenterOf(plot.at(12, 15, 12));
            var fairyType = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            for (EntityType<?> type : List.of(EntityType.BOAT, EntityType.MINECART)) {
                for (boolean tame : new boolean[]{false, true}) {
                    var fairy = assertInstanceOf(TamableAnimal.class, fairyType.create(level));
                    var vehicle = type.create(level);
                    assertNotNull(vehicle);
                    try {
                        if (tame) fairy.tame(owner);
                        fairy.setNoGravity(true);
                        fairy.setPos(point);
                        vehicle.setPos(point);
                        vehicle.setNoGravity(true);
                        if (type == EntityType.MINECART) vehicle.setDeltaMovement(0.3, 0, 0);
                        assertTrue(level.addFreshEntity(fairy));
                        assertTrue(level.addFreshEntity(vehicle));

                        // The ownerless control must board through the real vanilla collision code.
                        level.tickNonPassenger(vehicle);
                        if (tame) {
                            assertFalse(fairy.isPassenger(), "Automatic boarding on " + type);
                            assertFalse(fairy.startRiding(vehicle));
                            assertTrue(fairy.startRiding(vehicle, true));
                        }
                        assertSame(vehicle, fairy.getVehicle(), "Ownerless or forced boarding failed for " + type);
                    } finally {
                        fairy.discard();
                        vehicle.discard();
                    }
                }
            }
        });
    }
}
