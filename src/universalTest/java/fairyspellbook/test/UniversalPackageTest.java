package fairyspellbook.test;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.magicterra.stagewright.test.Bot;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@Scene("fairy_spellbook")
class UniversalPackageTest {
    @Test
    void installedVariantRegistersAndCasts(Game game, @Bot.Name("UniversalCaster") Bot bot) {
        var modern = usesIron4();
        var summonType = BuiltInRegistries.ENTITY_TYPE.get(id("summoned_cirno"));
        assertNotNull(summonType);

        bot.runOnServer(player -> {
            assertTrue(player.getServer().isDedicatedServer());
            assertTrue(player.getServer().getRecipeManager().byKey(id("arcane_candy")).isPresent());
            castIceFairy(player, modern);
        });
        game.await().within(100).as("Ice Fairy summoned from the installed variant").until(() -> bot.onServer(player -> {
            var bounds = new AABB(player.blockPosition()).inflate(24);
            return !player.serverLevel().getEntities(summonType, bounds, entity -> entity.isAlive()).isEmpty();
        }));
        bot.runOnServer(player -> {
            var bounds = new AABB(player.blockPosition()).inflate(24);
            var cirno = assertInstanceOf(TamableAnimal.class,
                player.serverLevel().getEntities(summonType, bounds, Entity::isAlive).getFirst());
            assertEquals(player.getUUID(), cirno.getOwnerUUID());
            assertEquals(50.0f, cirno.getMaxHealth(), 0.01f);
            assertEquals("cn.blockforge.generated.fairyspellbook." + (modern ? "" : "iron3.") + "entity.SummonedCirnoEntity",
                cirno.getClass().getName());
            castIceFairy(player, modern);
        });
        game.await().within(100).as("Ice Fairy recalled").until(() -> bot.onServer(player ->
            player.serverLevel().getEntities(summonType, new AABB(player.blockPosition()).inflate(24), Entity::isAlive).isEmpty()));
    }

    static boolean usesIron4() {
        return ModList.get().getModContainerById("irons_spellbooks").orElseThrow().getModInfo().getVersion()
            .compareTo(new DefaultArtifactVersion("1.21.1-4.0.0")) >= 0;
    }

    private static void castIceFairy(net.minecraft.server.level.ServerPlayer player, boolean modern) {
        var source = player.createCommandSourceStack().withPermission(4);
        String command = (modern ? "cast entity @s " : "cast @s ") + "fairy_spellbook:ice_fairy 2";
        try {
            assertTrue(player.getServer().getCommands().getDispatcher().execute(command, source) > 0, command);
        } catch (CommandSyntaxException error) {
            throw new AssertionError(command, error);
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("fairy_spellbook", path);
    }
}
