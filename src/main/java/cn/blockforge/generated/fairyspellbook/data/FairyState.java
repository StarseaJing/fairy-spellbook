package cn.blockforge.generated.fairyspellbook.data;

import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.ISpellContainer;
import io.redspace.ironsspellbooks.api.spells.SpellData;
import io.redspace.ironsspellbooks.registries.ItemRegistry;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

public class FairyState {
   public static final int SPELL_SLOT_COUNT = 6;
   public static final int COMBAT_SLOT_COUNT = 4;
   /** 女仆妖精固定 6 格（4 战斗 + 2 辅助）；琪露诺等固定技能组最多用到这里。 */
   public static final int MAX_SPELL_SLOTS = 12;
   public static final int MODE_RANGED = 0;
   public static final int MODE_MELEE = 1;
   public static final int MODE_SELF_BUFF = 2;
   public static final int MODE_HEAL = 0;
   public static final int MODE_BOOST = 1;
   public static final int MODE_SELF_HEAL = 2;
   public static final int STANCE_ORBIT = 0;
   public static final int STANCE_DASH = 1;
   public static final int STANCE_RETREAT = 2;
   public static final int STYLE_NONE = 0;
   public static final int STYLE_RANGED = 1;
   public static final int STYLE_MELEE = 2;
   public static final int BEHAVIOUR_FOLLOW = 0;
   public static final int BEHAVIOUR_SIT = 1;
   public static final int BEHAVIOUR_WANDER = 2;
   public static final int MIN_WANDER_RADIUS = 4;
   public static final int MAX_WANDER_RADIUS = 64;
   public static final int DEFAULT_WANDER_RADIUS = 10;
   private static final String[] COMBAT_MODE_NAMES = new String[]{"ranged", "melee", "self_buff"};
   private static final String[] SUPPORT_MODE_NAMES = new String[]{"heal", "boost", "self_heal"};
   private int behaviour = 0;
   private int spellSlotCount = SPELL_SLOT_COUNT;
   private int combatSlotCount = COMBAT_SLOT_COUNT;
   private final ItemStack[] spells = new ItemStack[MAX_SPELL_SLOTS];
   private final long[] spellReadyAt = new long[MAX_SPELL_SLOTS];
   private final long[] spellCooldownTotal = new long[MAX_SPELL_SLOTS];
   private final int[] slotModes = new int[MAX_SPELL_SLOTS];
   private long nextCastAt;
   private int wanderRadius = 10;
   private Vec3 wanderCenter;
   private boolean autoAttack;
   private boolean barrageAttack = true;
   private int lastCastSlot = -1;
   private int lastCombatStyle = 0;
   private int stance = 0;
   private long stanceUntil;
   private final MagicData magicData = new MagicData(true);
   @Nullable
   private FairyState.ContinuousCastSession continuousCast;
   @Nullable
   private FairyState.MultiCastSession multiCast;
   @Nullable
   private FairyState.SummonSession summonSession;
   private long lastCombatTick;
   /**
    * 仇恨记忆：上一次真正在打的敌人。敌人用隐身术之类的法术清掉妖精的目标后，
    * 还能凭这份记忆把仇恨找回来继续打。
    */
   @Nullable
   private UUID aggroTargetUuid;
   private long aggroTargetUntil;
   private double lastAppliedPowerMultiplier = Double.NaN;

   public FairyState() {
      for (int i = 0; i < MAX_SPELL_SLOTS; i++) {
         this.spells[i] = ItemStack.EMPTY;
      }
   }

   public int getSpellSlotCount() {
      return this.spellSlotCount;
   }

   public int getCombatSlotCount() {
      return this.combatSlotCount;
   }

   public boolean isCombatSlot(int slot) {
      return slot >= 0 && slot < this.combatSlotCount;
   }

   /** 设置这只妖精实际使用的槽位布局（女仆妖精是 6/4，琪露诺是 10/8）。 */
   public void setSpellSlotLayout(int totalSlots, int combatSlots) {
      this.spellSlotCount = Math.max(1, Math.min(MAX_SPELL_SLOTS, totalSlots));
      this.combatSlotCount = Math.max(0, Math.min(this.spellSlotCount, combatSlots));
   }

   public static int modeCount(int slot) {
      if (slot < 0 || slot >= 6) {
         return 0;
      }

      return slot < 4 ? COMBAT_MODE_NAMES.length : SUPPORT_MODE_NAMES.length;
   }

   public static String modeName(int slot, int mode) {
      String[] names = slot < 4 ? COMBAT_MODE_NAMES : SUPPORT_MODE_NAMES;
      return names[Math.floorMod(mode, names.length)];
   }

   public static String modeTranslationKey(int slot, int mode) {
      return "mode.fairy_spellbook." + modeName(slot, mode);
   }

   public int getSlotMode(int slot) {
      return slot >= 0 && slot < this.spellSlotCount ? Math.floorMod(this.slotModes[slot], 3) : 0;
   }

   public void setSlotMode(int slot, int mode) {
      if (slot >= 0 && slot < this.spellSlotCount) {
         this.slotModes[slot] = Math.floorMod(mode, 3);
      }
   }

   public boolean isSitting() {
      return this.behaviour == 1;
   }

   public int getBehaviour() {
      return this.behaviour;
   }

   public void setBehaviour(int behaviour) {
      this.behaviour = Math.floorMod(behaviour, 3);
   }

   public boolean isWandering() {
      return this.behaviour == 2;
   }

   public int nextBehaviour() {
      return (this.behaviour + 1) % 3;
   }

   /** 行动模式对应的本地化键：待机 / 跟随 / 游荡。 */
   public static String behaviourTranslationKey(int behaviour) {
      return switch (Math.floorMod(behaviour, 3)) {
         case 1 -> "message.fairy_spellbook.sitting";
         case 2 -> "message.fairy_spellbook.wandering";
         default -> "message.fairy_spellbook.following";
      };
   }

   public int getWanderRadius() {
      return this.wanderRadius;
   }

   public void setWanderRadius(int wanderRadius) {
      this.wanderRadius = Math.max(4, Math.min(64, wanderRadius));
   }

   public boolean hasWanderCenter() {
      return this.wanderCenter != null;
   }

   @Nullable
   public Vec3 getWanderCenter() {
      return this.wanderCenter;
   }

   public void setWanderCenter(double x, double y, double z) {
      this.wanderCenter = new Vec3(x, y, z);
   }

   public boolean isAutoAttackEnabled() {
      return this.autoAttack;
   }

   public void setAutoAttackEnabled(boolean autoAttack) {
      this.autoAttack = autoAttack;
   }

   public boolean isBarrageAttackEnabled() {
      return this.barrageAttack;
   }

   public void setBarrageAttackEnabled(boolean barrageAttack) {
      this.barrageAttack = barrageAttack;
   }

   public ItemStack getSpell(int index) {
      return index >= 0 && index < this.spellSlotCount ? this.spells[index] : ItemStack.EMPTY;
   }

   public void setSpell(int index, ItemStack stack) {
      if (index >= 0 && index < this.spellSlotCount) {
         this.spells[index] = stack == null ? ItemStack.EMPTY : stack;
      }
   }

   public boolean isSpellReady(int index, long gameTime) {
      return index >= 0 && index < this.spellSlotCount && gameTime >= this.spellReadyAt[index];
   }

   public void setSpellCooldown(int index, long readyAt) {
      if (index >= 0 && index < this.spellSlotCount) {
         this.spellReadyAt[index] = readyAt;
      }
   }

   public void setSpellCooldown(int index, long readyAt, long totalTicks) {
      if (index >= 0 && index < this.spellSlotCount) {
         this.spellReadyAt[index] = readyAt;
         this.spellCooldownTotal[index] = Math.max(0L, totalTicks);
      }
   }

   /** 清掉某一格的法术冷却：该槽位换掉或卸下卷轴后，这一格不再被上一个法术的冷却占着。 */
   public void clearSpellCooldown(int index) {
      if (index >= 0 && index < this.spellSlotCount) {
         this.spellReadyAt[index] = 0L;
         this.spellCooldownTotal[index] = 0L;
      }
   }

   public long getSpellReadyAt(int index) {
      return index >= 0 && index < this.spellSlotCount ? this.spellReadyAt[index] : 0L;
   }

   public long getSpellCooldownTotal(int index) {
      return index >= 0 && index < this.spellSlotCount ? this.spellCooldownTotal[index] : 0L;
   }

   public long getNextCastAt() {
      return this.nextCastAt;
   }

   public void setNextCastAt(long nextCastAt) {
      this.nextCastAt = nextCastAt;
   }

   public boolean hasAnySpell() {
      for (int i = 0; i < this.spellSlotCount; i++) {
         if (!this.spells[i].isEmpty()) {
            return true;
         }
      }

      return false;
   }

   public int getLastCastSlot() {
      return this.lastCastSlot;
   }

   public void setLastCastSlot(int lastCastSlot) {
      this.lastCastSlot = lastCastSlot;
   }

   public int getLastCombatStyle() {
      return this.lastCombatStyle;
   }

   public void setLastCombatStyle(int lastCombatStyle) {
      this.lastCombatStyle = lastCombatStyle;
   }

   public int getStance(long gameTime) {
      return gameTime <= this.stanceUntil ? this.stance : 0;
   }

   public void setStance(int stance, long until) {
      this.stance = stance;
      this.stanceUntil = until;
   }

   public MagicData getMagicData() {
      return this.magicData;
   }

   @Nullable
   public FairyState.ContinuousCastSession getContinuousCast() {
      return this.continuousCast;
   }

   public boolean isContinuousCasting() {
      return this.continuousCast != null;
   }

   public void setContinuousCast(@Nullable FairyState.ContinuousCastSession session) {
      this.continuousCast = session;
   }

   @Nullable
   public FairyState.MultiCastSession getMultiCast() {
      return this.multiCast;
   }

   public boolean isMultiCasting() {
      return this.multiCast != null;
   }

   public void setMultiCast(@Nullable FairyState.MultiCastSession session) {
      this.multiCast = session;
   }

   @Nullable
   public FairyState.SummonSession getSummonSession() {
      return this.summonSession;
   }

   public boolean hasSummonSession() {
      return this.summonSession != null;
   }

   public void setSummonSession(@Nullable FairyState.SummonSession session) {
      this.summonSession = session;
   }

   public long getLastCombatTick() {
      return this.lastCombatTick;
   }

   public void setLastCombatTick(long lastCombatTick) {
      this.lastCombatTick = lastCombatTick;
   }

   /** 记住当前在打的敌人，并刷新仇恨记忆的保留时间。 */
   public void rememberAggroTarget(@Nullable UUID targetUuid, long until) {
      this.aggroTargetUuid = targetUuid;
      this.aggroTargetUntil = targetUuid == null ? 0L : until;
   }

   @Nullable
   public UUID getAggroTargetUuid() {
      return this.aggroTargetUuid;
   }

   public long getAggroTargetUntil() {
      return this.aggroTargetUntil;
   }

   public void clearAggroTarget() {
      this.aggroTargetUuid = null;
      this.aggroTargetUntil = 0L;
   }

   public double getLastAppliedPowerMultiplier() {
      return this.lastAppliedPowerMultiplier;
   }

   public void setLastAppliedPowerMultiplier(double multiplier) {
      this.lastAppliedPowerMultiplier = multiplier;
   }

   public CompoundTag saveToTag(HolderLookup.Provider registries) {
      CompoundTag tag = new CompoundTag();
      tag.putInt("Behaviour", this.behaviour);
      tag.putInt("SpellSlotCount", this.spellSlotCount);
      tag.putInt("CombatSlotCount", this.combatSlotCount);
      ListTag list = new ListTag();

      for (int i = 0; i < this.spellSlotCount; i++) {
         ItemStack stack = this.spells[i];
         CompoundTag entry = new CompoundTag();
         if (!stack.isEmpty()) {
            entry = (CompoundTag)stack.save(registries);
         }

         list.add(entry);
      }

      tag.put("Spells", list);
      tag.putIntArray("Modes", java.util.Arrays.copyOf(this.slotModes, this.spellSlotCount));
      tag.putInt("WanderRadius", this.wanderRadius);
      tag.putBoolean("AutoAttack", this.autoAttack);
      tag.putBoolean("BarrageAttack", this.barrageAttack);
      if (this.wanderCenter != null) {
         tag.putBoolean("HasWanderCenter", true);
         tag.putDouble("WanderX", this.wanderCenter.x);
         tag.putDouble("WanderY", this.wanderCenter.y);
         tag.putDouble("WanderZ", this.wanderCenter.z);
      }

      // 召唤会话和脱战计时也要跟着存档走，区块卸载重载后召唤物才不会失去“10 秒自动收回”。
      if (this.summonSession != null) {
         CompoundTag summonTag = new CompoundTag();
         summonTag.putInt("Slot", this.summonSession.getSlot());
         SpellData spellData = this.summonSession.getSpellData();
         if (spellData != null && spellData.getSpell() != null) {
            summonTag.putString("Spell", spellData.getSpell().getSpellId());
            summonTag.putInt("SpellLevel", Math.max(1, spellData.getLevel()));
         }

         ListTag summons = new ListTag();
         for (UUID uuid : this.summonSession.getSummons()) {
            if (uuid != null) {
               summons.add(new LongArrayTag(new long[]{uuid.getMostSignificantBits(), uuid.getLeastSignificantBits()}));
            }
         }

         summonTag.put("Summons", summons);
         tag.put("SummonSession", summonTag);
      }

      tag.putLong("LastCombatTick", this.lastCombatTick);
      if (this.aggroTargetUuid != null) {
         tag.putString("AggroTarget", this.aggroTargetUuid.toString());
         tag.putLong("AggroTargetUntil", this.aggroTargetUntil);
      }

      return tag;
   }

   static ItemStack readSpellStack(HolderLookup.Provider registries, CompoundTag entry) {
      if (!entry.contains("Count") || !"irons_spellbooks:scroll".equals(entry.getString("id"))) {
         return ItemStack.parseOptional(registries, entry);
      }

      // Minecraft upgrades equipment inside structure templates, but FairyState is mod-owned NBT.
      var legacy = entry.getCompound("tag").getCompound("irons_spellbooks:spell_container")
         .getList("data", net.minecraft.nbt.Tag.TAG_COMPOUND);
      if (legacy.isEmpty()) {
         return ItemStack.EMPTY;
      }
      CompoundTag data = legacy.getCompound(0);
      var spell = SpellRegistry.getSpell(data.getString("id"));
      int rank = data.getInt("level");
      if (spell == SpellRegistry.none() || rank <= 0) {
         return ItemStack.EMPTY;
      }
      ItemStack scroll = new ItemStack(ItemRegistry.SCROLL.get(), Math.max(1, entry.getByte("Count")));
      ISpellContainer.createScrollContainer(spell, rank, scroll);
      return scroll;
   }

   public void loadFromTag(CompoundTag tag, HolderLookup.Provider registries) {
      this.behaviour = Math.floorMod(tag.getInt("Behaviour"), 3);
      int totalSlots = tag.contains("SpellSlotCount") ? tag.getInt("SpellSlotCount") : SPELL_SLOT_COUNT;
      int combatSlots = tag.contains("CombatSlotCount") ? tag.getInt("CombatSlotCount") : COMBAT_SLOT_COUNT;
      this.setSpellSlotLayout(totalSlots, combatSlots);
      ListTag list = tag.getList("Spells", 10);

      for (int i = 0; i < MAX_SPELL_SLOTS; i++) {
         if (i < this.spellSlotCount && i < list.size()) {
            CompoundTag entry = list.getCompound(i);
            this.spells[i] = readSpellStack(registries, entry);
         } else {
            this.spells[i] = ItemStack.EMPTY;
         }
      }

      int[] modes = tag.getIntArray("Modes");

      for (int ix = 0; ix < MAX_SPELL_SLOTS; ix++) {
         this.slotModes[ix] = ix < this.spellSlotCount && ix < modes.length ? Math.floorMod(modes[ix], 3) : 0;
      }

      this.setWanderRadius(tag.contains("WanderRadius") ? tag.getInt("WanderRadius") : 10);
      this.autoAttack = tag.getBoolean("AutoAttack");
      this.barrageAttack = !tag.contains("BarrageAttack") || tag.getBoolean("BarrageAttack");
      if (tag.getBoolean("HasWanderCenter")) {
         this.wanderCenter = new Vec3(tag.getDouble("WanderX"), tag.getDouble("WanderY"), tag.getDouble("WanderZ"));
      } else {
         this.wanderCenter = null;
      }

      this.summonSession = null;
      if (tag.contains("SummonSession", 10)) {
         CompoundTag summonTag = tag.getCompound("SummonSession");
         ListTag summons = summonTag.getList("Summons", 12);
         java.util.Set<UUID> uuids = new java.util.HashSet<>();

         for (int i = 0; i < summons.size(); i++) {
            long[] pair = summons.getLongArray(i);
            if (pair.length == 2) {
               uuids.add(new UUID(pair[0], pair[1]));
            }
         }

         SpellData spellData = null;
         String spellId = summonTag.getString("Spell");
         if (!spellId.isEmpty()) {
            net.minecraft.resources.ResourceLocation id = net.minecraft.resources.ResourceLocation.tryParse(spellId);
            io.redspace.ironsspellbooks.api.spells.AbstractSpell spell = id == null
               ? null
               : io.redspace.ironsspellbooks.api.registry.SpellRegistry.getSpell(id);
            if (spell != null && spell != io.redspace.ironsspellbooks.api.registry.SpellRegistry.none()) {
               spellData = new SpellData(spell, Math.max(1, summonTag.getInt("SpellLevel")));
            }
         }

         this.summonSession = new FairyState.SummonSession(summonTag.getInt("Slot"), spellData, uuids);
      }

      this.lastCombatTick = tag.contains("LastCombatTick") ? tag.getLong("LastCombatTick") : 0L;
      this.aggroTargetUuid = null;
      this.aggroTargetUntil = 0L;
      if (tag.contains("AggroTarget", 8)) {
         try {
            this.aggroTargetUuid = UUID.fromString(tag.getString("AggroTarget"));
            this.aggroTargetUntil = tag.getLong("AggroTargetUntil");
         } catch (IllegalArgumentException ignored) {
            this.aggroTargetUuid = null;
            this.aggroTargetUntil = 0L;
         }
      }
   }

   public static final class ContinuousCastSession {
      private final int slot;
      private final SpellData spellData;
      @Nullable
      private UUID targetUuid;
      private final boolean melee;
      private long targetLostAt;

      public ContinuousCastSession(int slot, SpellData spellData, @Nullable UUID targetUuid, boolean melee) {
         this.slot = slot;
         this.spellData = spellData;
         this.targetUuid = targetUuid;
         this.melee = melee;
         this.targetLostAt = -1L;
      }

      public int getSlot() {
         return this.slot;
      }

      public SpellData getSpellData() {
         return this.spellData;
      }

      @Nullable
      public UUID getTargetUuid() {
         return this.targetUuid;
      }

      public void setTargetUuid(@Nullable UUID targetUuid) {
         this.targetUuid = targetUuid;
      }

      public long getTargetLostAt() {
         return this.targetLostAt;
      }

      public void setTargetLostAt(long targetLostAt) {
         this.targetLostAt = targetLostAt;
      }

      public boolean isMelee() {
         return this.melee;
      }
   }

   public static final class MultiCastSession {
      private final int slot;
      private final SpellData spellData;
      @Nullable
      private UUID targetUuid;
      private final boolean melee;
      private final int segmentIntervalTicks;
      private int remainingSegments;
      private long nextSegmentAt;
      private long targetLostAt;

      public MultiCastSession(
         int slot,
         SpellData spellData,
         @Nullable UUID targetUuid,
         boolean melee,
         int remainingSegments,
         long nextSegmentAt,
         int segmentIntervalTicks
      ) {
         this.slot = slot;
         this.spellData = spellData;
         this.targetUuid = targetUuid;
         this.melee = melee;
         this.segmentIntervalTicks = segmentIntervalTicks;
         this.remainingSegments = remainingSegments;
         this.nextSegmentAt = nextSegmentAt;
         this.targetLostAt = -1L;
      }

      public int getSlot() {
         return this.slot;
      }

      public SpellData getSpellData() {
         return this.spellData;
      }

      @Nullable
      public UUID getTargetUuid() {
         return this.targetUuid;
      }

      public void setTargetUuid(@Nullable UUID targetUuid) {
         this.targetUuid = targetUuid;
      }

      public boolean isMelee() {
         return this.melee;
      }

      /** 当前这一段施法结束后，距离下一段的间隔 tick。 */
      public int getSegmentIntervalTicks() {
         return this.segmentIntervalTicks;
      }

      public int getRemainingSegments() {
         return this.remainingSegments;
      }

      public void setRemainingSegments(int remainingSegments) {
         this.remainingSegments = remainingSegments;
      }

      public long getNextSegmentAt() {
         return this.nextSegmentAt;
      }

      public void setNextSegmentAt(long nextSegmentAt) {
         this.nextSegmentAt = nextSegmentAt;
      }

      public long getTargetLostAt() {
         return this.targetLostAt;
      }

      public void setTargetLostAt(long targetLostAt) {
         this.targetLostAt = targetLostAt;
      }
   }

   public static final class SummonSession {
      private final int slot;
      private final SpellData spellData;
      private final java.util.Set<UUID> summons;

      public SummonSession(int slot, SpellData spellData, java.util.Set<UUID> summons) {
         this.slot = slot;
         this.spellData = spellData;
         this.summons = summons;
      }

      public int getSlot() {
         return this.slot;
      }

      public SpellData getSpellData() {
         return this.spellData;
      }

      public java.util.Set<UUID> getSummons() {
         return this.summons;
      }
   }
}
