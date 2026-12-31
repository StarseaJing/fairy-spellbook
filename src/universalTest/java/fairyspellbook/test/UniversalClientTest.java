package fairyspellbook.test;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import io.redspace.ironsspellbooks.entity.mobs.frozen_humanoid.FrozenHumanoid;
import java.util.List;
import java.util.HashSet;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import net.magicterra.stagewright.test.Game;
import net.magicterra.stagewright.test.Scene;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

@Scene("fairy_spellbook_client")
class UniversalClientTest {
    @Test
    void legacyFairyChargeModelsFollowTheTimedCast(Game game) {
        assumeFalse(UniversalPackageTest.usesIron4());
        var client = Minecraft.getInstance();
        client.submit(() -> {
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var fairy = assertInstanceOf(LivingEntity.class, type.create(client.level));
            var renderer = client.getEntityRenderDispatcher().getRenderer(fairy);
            try (var storage = new ByteBufferBuilder(4096)) {
                var buffers = MultiBufferSource.immediate(storage);
                var usedTypes = new HashSet<RenderType>();
                MultiBufferSource trackedBuffers = renderType -> {
                    usedTypes.add(renderType);
                    return buffers.getBuffer(renderType);
                };
                var pose = new PoseStack();
                var showCast = fairy.getClass().getMethod("showCast", String.class, boolean.class, boolean.class);
                var stop = fairy.getClass().getMethod("stopCastAnimation");
                renderer.render(fairy, 0, 0, pose, trackedBuffers, LightTexture.FULL_BRIGHT);
                buffers.endBatch();
                var idleTypes = new HashSet<>(usedTypes);

                for (String spell : List.of("magic_arrow", "lightning_lance", "fire_arrow", "poison_arrow")) {
                    usedTypes.clear();
                    showCast.invoke(fairy, "irons_spellbooks:" + spell, false, true);
                    renderer.render(fairy, 0, 0, pose, trackedBuffers, LightTexture.FULL_BRIGHT);
                    buffers.endBatch();
                    assertTrue(pose.clear(), spell);
                    assertFalse(idleTypes.containsAll(usedTypes), "Missing charge model for " + spell);

                    usedTypes.clear();
                    showCast.invoke(fairy, "irons_spellbooks:" + spell, true, false);
                    renderer.render(fairy, 0, 0, pose, trackedBuffers, LightTexture.FULL_BRIGHT);
                    buffers.endBatch();
                    assertEquals(idleTypes, usedTypes, "Charge model remained after release for " + spell);

                    showCast.invoke(fairy, "irons_spellbooks:" + spell, false, true);
                    stop.invoke(fairy);
                    usedTypes.clear();
                    renderer.render(fairy, 0, 0, pose, trackedBuffers, LightTexture.FULL_BRIGHT);
                    buffers.endBatch();
                    assertEquals(idleTypes, usedTypes, "Charge model remained after interruption for " + spell);
                }
            } catch (ReflectiveOperationException error) {
                throw new AssertionError(error);
            }
        }).join();
    }

    @Test
    void fairyBlessingNamesTheCasterInThePlayersActionBar(Game game) throws ReflectiveOperationException {
        var overlayField = Gui.class.getDeclaredField("overlayMessageString");
        overlayField.setAccessible(true);
        var client = Minecraft.getInstance();
        String casterName = "Blessing Caster";
        var fairyId = new AtomicReference<UUID>();
        try {
            game.runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                var level = player.serverLevel();
                var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
                var fairy = assertInstanceOf(TamableAnimal.class, type.create(level));
                fairy.setOwnerUUID(player.getUUID());
                fairy.setTame(true, false);
                fairy.setNoAi(true);
                fairy.setNoGravity(true);
                fairy.setCustomName(Component.literal(casterName));
                fairy.setPos(player.position().add(2, 1, 0));
                fairy.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
                fairy.setYHeadRot(fairy.getYRot());
                assertTrue(level.addFreshEntity(fairy));
                fairyId.set(fairy.getUUID());
                if (UniversalPackageTest.usesIron4()) {
                    castIron4Blessing(fairy, player);
                } else {
                    String command = "cast " + fairy.getUUID() + " fairy_spellbook:fairy_blessing 1";
                    server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), command);
                }
            });
            game.await().within(100).as("Fairy Blessing action bar names the other caster").until(() -> client.submit(() -> {
                try {
                    return overlayField.get(client.gui) instanceof Component message
                        && message.getContents() instanceof TranslatableContents text
                        && text.getKey().equals("message.fairy_spellbook.blessed_by")
                        && text.getArgs().length == 1
                        && text.getArgs()[0] instanceof Component name && name.getString().equals(casterName);
                } catch (IllegalAccessException error) {
                    throw new AssertionError(error);
                }
            }).join());
        } finally {
            game.runOnServer(server -> {
                var player = server.getPlayerList().getPlayers().getFirst();
                if (fairyId.get() != null && player.serverLevel().getEntity(fairyId.get()) instanceof TamableAnimal fairy) {
                    fairy.discard();
                }
            });
        }
    }

    private static void castIron4Blessing(TamableAnimal fairy, ServerPlayer recipient) {
        // Drive the fairy's normal support cast. The generic command doesn't supply an AI target.
        String base = "cn.blockforge.generated.fairyspellbook.";
        try {
            var state = fairy.getClass().getMethod("getFairyState").invoke(fairy);
            var stateType = state.getClass();
            int slot = (int) stateType.getMethod("getCombatSlotCount").invoke(state);
            int boost = stateType.getField("MODE_BOOST").getInt(null);
            var registry = Class.forName(base + "FairySpellbook");
            var spell = ((Supplier<?>) registry.getField("FAIRY_BLESSING_SPELL").get(null)).get();
            var spellType = Class.forName("io.redspace.ironsspellbooks.spells.AbstractSpell");
            var scroll = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("irons_spellbooks", "scroll")));
            Class.forName(base + "spell.FairyScrolls").getMethod("set", spellType, int.class, ItemStack.class).invoke(null, spell, 1, scroll);
            stateType.getMethod("setSpell", int.class, ItemStack.class).invoke(state, slot, scroll);
            stateType.getMethod("setSlotMode", int.class, int.class).invoke(state, slot, boost);
            var caster = Class.forName(base + "spell.FairySpellCaster");
            var data = caster.getMethod("readScroll", ItemStack.class).invoke(null, scroll);
            assertNotNull(data);
            var cast = caster.getMethod("cast", fairy.getClass(), stateType, int.class, data.getClass(), LivingEntity.class, boolean.class);
            assertEquals("CONTINUOUS_STARTED", cast.invoke(null, fairy, state, slot, data, recipient, false).toString());
        } catch (ReflectiveOperationException error) {
            throw new AssertionError(error);
        }
    }

    @Test
    void selectedVariantRegistersClientRenderers(Game game) {
        var client = Minecraft.getInstance();
        client.submit(() -> {
            var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", "tamable_fairy"));
            var fairy = type.create(client.level);
            assertNotNull(fairy);
            var location = client.getEntityRenderDispatcher().getRenderer(fairy).getClass().getName();
            assertEquals("cn.blockforge.generated.fairyspellbook."
                + (UniversalPackageTest.usesIron4() ? "" : "iron3.") + "client.TamableFairyRenderer", location);
        }).join();
    }

    @Test
    void iceShadowCanRenderVanillaModels(Game game) {
        var client = Minecraft.getInstance();
        client.submit(() -> {
            try (var storage = new ByteBufferBuilder(4096)) {
                var buffers = MultiBufferSource.immediate(storage);
                // Warden and creeper use unarmed models. Skeleton exercises the normal armed path.
                for (var type : List.of(EntityType.WARDEN, EntityType.CREEPER, EntityType.SKELETON)) {
                    var entity = type.create(client.level);
                    assertNotNull(entity);
                    assertIceShadowRenders(client, entity, buffers);
                }
            }
        }).join();
    }

    @Test
    void iceShadowCanRenderFairyModels(Game game) {
        var client = Minecraft.getInstance();
        client.submit(() -> {
            var dispatcher = client.getEntityRenderDispatcher();
            try (var storage = new ByteBufferBuilder(4096)) {
                var buffers = MultiBufferSource.immediate(storage);
                for (String path : List.of("summoned_cirno", "tamable_fairy")) {
                    var type = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("fairy_spellbook", path));
                    var fairy = assertInstanceOf(LivingEntity.class, type.create(client.level), path);
                    assertIceShadowRenders(client, fairy, buffers);

                    var fairyRenderer = assertInstanceOf(LivingEntityRenderer.class, dispatcher.getRenderer(fairy));
                    var model = assertInstanceOf(ArmedModel.class, fairyRenderer.getModel(), path);
                    var left = new PoseStack();
                    var right = new PoseStack();
                    model.translateToHand(HumanoidArm.LEFT, left);
                    model.translateToHand(HumanoidArm.RIGHT, right);
                    assertTrue(left.clear() && right.clear(), path);
                    assertNotEquals(left.last().pose(), right.last().pose(), "Expected distinct hand transforms for " + path);
                }
            }
        }).join();
    }

    private static void assertIceShadowRenders(Minecraft client, LivingEntity original, MultiBufferSource.BufferSource buffers) {
        var shadow = new FrozenHumanoid(client.level, original);
        var pose = new PoseStack();
        client.getEntityRenderDispatcher().getRenderer(shadow).render(shadow, 0.0F, 0.0F, pose, buffers, LightTexture.FULL_BRIGHT);
        buffers.endBatch();
        assertTrue(pose.clear(), () -> "Ice Shadow left an unbalanced pose stack for " + original.getType());
        var data = new CompoundTag();
        shadow.addAdditionalSaveData(data);
        assertEquals(BuiltInRegistries.ENTITY_TYPE.getKey(original.getType()).toString(), data.getString("entityToCopy"),
            "Ice Shadow renderer discarded the copied model");
    }
}
