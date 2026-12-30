package cn.blockforge.generated.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.YoruEntity;
import cn.blockforge.generated.fairyspellbook.client.FairyBoxScreen;
import cn.blockforge.generated.fairyspellbook.data.FairyBoxData;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.file.Path;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

@Scene("fairy_spellbook_client")
class StandaloneTest {
   @Test void onlyTemporaryEntitiesImplementIronSummonRecall() {
      assertTrue(IMagicSummon.class.isAssignableFrom(SummonedFairyEntity.class));
      assertTrue(IMagicSummon.class.isAssignableFrom(SummonedCirnoEntity.class));
      assertFalse(IMagicSummon.class.isAssignableFrom(TamableFairyEntity.class));
      assertFalse(IMagicSummon.class.isAssignableFrom(CirnoEntity.class));
   }

   @Test void entityRenderersLoad(Game game) {
      var client = Minecraft.getInstance();
      assertTrue(client.submit(() -> {
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(client.level);
         var cirno = FairySpellbook.CIRNO.get().create(client.level);
         var luna = FairySpellbook.LUNA.get().create(client.level);
         assertNotNull(luna);
         var lunaRenderer = assertInstanceOf(cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer.class,
            client.getEntityRenderDispatcher().getRenderer(luna));
         assertEquals("fairy_spellbook:textures/entity/maid_fairy/luna.png", lunaRenderer.getTextureLocation(luna).toString());
         var yoru = FairySpellbook.YORU.get().create(client.level);
         assertNotNull(yoru);
         var yoruRenderer = assertInstanceOf(cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer.class,
            client.getEntityRenderDispatcher().getRenderer(yoru));
         assertEquals("fairy_spellbook:textures/entity/maid_fairy/yoru.png", yoruRenderer.getTextureLocation(yoru).toString());
         return client.getEntityRenderDispatcher().getRenderer(fairy)
            instanceof cn.blockforge.generated.fairyspellbook.client.TamableFairyRenderer
            && client.getEntityRenderDispatcher().getRenderer(cirno)
            instanceof cn.blockforge.generated.fairyspellbook.client.CirnoRenderer;
      }).join());
   }

   @Test void yoruRevivalOutlineReachesTheClientAndExpires(Game game) {
      var client = Minecraft.getInstance();
      var entityId = new AtomicInteger();
      game.runOnServer(server -> {
         var player = server.getPlayerList().getPlayers().getFirst();
         var level = player.serverLevel();
         var yoru = FairySpellbook.YORU.get().create(level);
         assertNotNull(yoru);
         yoru.setPos(player.position().add(3, 1, 0));
         yoru.setNoAi(true);
         yoru.setNoGravity(true);
         assertTrue(level.addFreshEntity(yoru));
         entityId.set(yoru.getId());
         assertTrue(yoru.hurt(level.damageSources().genericKill(), 1000));
         assertTrue(yoru.isAlive());
      });
      try {
         game.ticks(15);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertTrue(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFF0000, yoru.getTeamColor());
         }).join();

         game.ticks(100);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertTrue(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFF0000, yoru.getTeamColor());
         }).join();

         game.ticks(100);
         client.submit(() -> {
            var yoru = assertInstanceOf(YoruEntity.class, client.level.getEntity(entityId.get()));
            assertFalse(client.shouldEntityAppearGlowing(yoru));
            assertEquals(0xFFFFFF, yoru.getTeamColor());
         }).join();
      } finally {
         game.runOnServer(server -> {
            var player = server.getPlayerList().getPlayers().getFirst();
            var yoru = player.serverLevel().getEntity(entityId.get());
            if (yoru != null) yoru.discard();
         });
      }
   }

   @Test void fairyBoxRendersStoredFairyPreview(Game game) {
      var client = Minecraft.getInstance();
      ItemStack previous = client.submit(() -> {
         var player = client.player;
         assertNotNull(player);
         var fairy = FairySpellbook.TAMABLE_FAIRY.get().create(client.level);
         assertNotNull(fairy);
         fairy.setOwnerUUID(player.getUUID());
         fairy.setTame(true, false);
         fairy.setCustomName(Component.literal("Maid Fairy"));
         var box = new ItemStack(FairySpellbook.FAIRY_BOX.get());
         assertTrue(FairyBoxData.storeFairy(box, fairy, client.level.getGameTime()));
         var held = player.getMainHandItem();
         player.setItemInHand(InteractionHand.MAIN_HAND, box);
         FairyBoxScreen.open(InteractionHand.MAIN_HAND);
         return held;
      }).join();
      try {
         game.ticks(10);
         client.submit(() -> {
            assertInstanceOf(FairyBoxScreen.class, client.screen);
            String snapshot = System.getProperty("fairySpellbook.qa.screenshot");
            if (snapshot != null) {
               try (var image = Screenshot.takeScreenshot(client.getMainRenderTarget())) {
                  image.writeToFile(Path.of(snapshot));
               } catch (java.io.IOException error) {
                  throw new java.io.UncheckedIOException(error);
               }
            }
         }).join();
      } finally {
         client.submit(() -> {
            client.setScreen(null);
            client.player.setItemInHand(InteractionHand.MAIN_HAND, previous);
         }).join();
      }
   }

   @Test void maidSpellProviderSkipsOnlyLivingSong() throws ReflectiveOperationException {
      assumeTrue(ModList.get().isLoaded("touhou_little_maid_spell"));
      var providerType = Class.forName("com.github.yimeng261.maidspell.spell.providers.IronsSpellbooksProvider");
      var provider = providerType.getConstructor().newInstance();
      var collect = providerType.getDeclaredMethod("collectSpellFromSingleSpellBook", ItemStack.class, EntityMaid.class);
      collect.setAccessible(true);

      var song = new ItemStack(ItemRegistry.SCROLL.get());
      ISpellContainer.createScrollContainer(FairySpellbook.LIVING_SONG_SPELL.get(), 1, song);
      assertEquals(List.of(), collect.invoke(provider, song, null));

      var ordinary = new ItemStack(ItemRegistry.SCROLL.get());
      var spells = ISpellContainer.createScrollContainer(FairySpellbook.FAIRY_BLESSING_SPELL.get(), 1, ordinary);
      assertEquals(spells.getActiveSpells(), collect.invoke(provider, ordinary, null));
   }
}
