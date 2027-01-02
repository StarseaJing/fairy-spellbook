package qa.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.FairySpellbook;
import cn.blockforge.generated.fairyspellbook.data.FairyState;
import cn.blockforge.generated.fairyspellbook.spell.FairySpellCaster;
import com.mojang.authlib.GameProfile;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;

/** Dedicated-server coverage of both phase boundaries and actual damage after armor. */
final class FairyYoruRegression {
   static void verify(ServerLevel level) {
      long before = level.getDayTime();
      var messages = new ArrayList<Component>();
      ServerPlayer owner = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "PhaseOwner")) {
         @Override public void displayClientMessage(Component text, boolean actionBar) {
            if (actionBar) messages.add(text);
         }
      };
      Vec3 center = Vec3.atBottomCenterOf(level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 48));
      var yoru = FairySpellbook.YORU.get().create(level);
      var other = FairySpellbook.YORU.get().create(level);
      TamableAnimal first = yoru;
      TamableAnimal second = other;
      LivingEntity control = FairySpellbook.LUNA.get().create(level);
      LivingEntity caster = EntityType.IRON_GOLEM.create(level);
      try {
         owner.setPos(center);
         check(level.addFreshEntity(owner), "Cannot add phase owner");
         int offset = 0;
         level.setDayTime(12999);
         for (TamableAnimal animal : List.of(first, second)) {
            animal.setTame(true);
            animal.setOwnerUUID(owner.getUUID());
            animal.setPos(center.add(0, 0, ++offset));
            animal.setNoGravity(true);
            check(level.addFreshEntity(animal), "Cannot add Yoru");
            level.tickNonPassenger(animal);
         }
         check(messages.isEmpty(), "Load sent a phase notification");
         // The former extra melee slot may be empty in a world without its optional spell addon.
         var saved = first.saveWithoutId(new CompoundTag());
         var old = saved.getCompound("FairyState");
         old.putInt("SpellSlotCount", 16);
         old.putInt("CombatSlotCount", 14);
         old.getList("Spells", 10).add(9, new CompoundTag());
         TamableAnimal restored = FairySpellbook.YORU.get().create(level);
         restored.load(saved);
         var current = restored.saveWithoutId(new CompoundTag()).getCompound("FairyState");
         check(owner.getUUID().equals(restored.getOwnerUUID()), "Yoru lost owner on reload");
         check(current.getInt("SpellSlotCount") == 15 && current.getInt("CombatSlotCount") == 13
            && current.getList("Spells", 10).size() == 15, "Old Yoru slot layout persisted");
         check(current.getIntArray("Modes")[10] == FairyState.MODE_MELEE
            && current.getIntArray("Modes")[11] == FairyState.MODE_SELF_BUFF, "Yoru mode boundary shifted");
         for (String spell : List.of("irons_spellbooks:blood_slash", "irons_spellbooks:blood_needles")) {
            check(Arrays.equals(yoru.getCustomMultiCastConfig(spell, 1), new int[]{1, 1, 5}), "Day burst " + spell);
         }
         level.setDayTime(13000);
         level.tickNonPassenger(first);
         level.tickNonPassenger(second);
         check(messages.size() == 1 && isNotice(messages.get(0), "yoru_night"), "Missing or duplicate night notice " + messages);
         for (String spell : List.of("irons_spellbooks:blood_slash", "irons_spellbooks:blood_needles")) {
            check(Arrays.equals(yoru.getCustomMultiCastConfig(spell, 1), new int[]{2, 3, 5}), "Night burst " + spell);
         }
         level.setDayTime(23000);
         level.tickNonPassenger(first);
         check(messages.size() == 1, "Night ended early");
         var state = yoru.getFairyState();
         var slash = FairySpellCaster.readScroll(state.getSpell(1));
         state.setMultiCast(new FairyState.MultiCastSession(1, slash, null, false, 2, level.getGameTime() + 5, 5));
         level.setDayTime(23001);
         level.tickNonPassenger(first);
         level.tickNonPassenger(second);
         check(!state.isMultiCasting(), "Previous night's burst continued in daylight");
         check(messages.size() == 2 && isNotice(messages.get(1), "yoru_day"), "Missing or duplicate day notice " + messages);

         owner.setPos(center.add(0, -40, 0));
         level.setDayTime(13000);
         level.tickNonPassenger(first);
         check(messages.size() == 2, "Distant owner received a notice");
         check(first.hurt(level.damageSources().genericKill(), 1000) && first.getHealth() == first.getMaxHealth(), "Night revival not full");
         level.setDayTime(23001);
         check(second.hurt(level.damageSources().genericKill(), 1000) && second.getHealth() == second.getMaxHealth() / 2, "Day revival not half");

         LivingEntity victim = FairySpellbook.YORU.get().create(level);
         try {
            var holy = SpellRegistry.DIVINE_SMITE_SPELL.get().getDamageSource(caster);
            float a = victim.getHealth(), b = control.getHealth();
            check(victim.hurt(holy, 12) && control.hurt(holy, 12), "Failed to land Divine Smite");
            a -= victim.getHealth();
            b -= control.getHealth();
            check(b > 0 && Math.abs(a - b * 1.30F) < 0.001F, "Incorrect holy weakness " + a + " vs " + b);
            victim.invulnerableTime = 0;
            check(victim.hurt(holy, 1000) && victim.isDeadOrDying(), "Holy damage incorrectly triggered revival");
            System.out.println("FAIRY_YORU_PHASE_PASS: action bar, owner range, day/night bursts and revival, holy damage " + a + " vs " + b);
         } finally {
            victim.discard();
         }
      } finally {
         level.setDayTime(before);
         first.discard();
         second.discard();
         owner.discard();
         control.discard();
         caster.discard();
      }
   }

   private static boolean isNotice(Component message, String suffix) {
      return message.getContents() instanceof TranslatableContents data
         && data.getKey().equals("message.fairy_spellbook." + suffix)
         && TextColor.fromLegacyFormat(ChatFormatting.RED).equals(message.getStyle().getColor());
   }

   private static void check(boolean value, String message) {
      if (!value) throw new AssertionError(message);
   }
}
