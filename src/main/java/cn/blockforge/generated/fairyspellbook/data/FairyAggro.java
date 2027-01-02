package cn.blockforge.generated.fairyspellbook.data;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;

/** 只记录实际接战的对象。切换到被动模式时，丢弃仅由主动搜索得到的目标。 */
public final class FairyAggro {
   public static final double PURSUIT_RANGE = 48.0;
   public static final int MEMORY_TICKS = 200;
   private static final int MAX_TARGETS = 4;
   private final Deque<Threat> threats = new ArrayDeque<>();
   // 原版的两条战斗记录会保留多刻。每只妖精独立消费，不改玩家的数据，也不保存实体引用。
   private OwnerHit outgoing;
   private OwnerHit incoming;

   private record OwnerHit(int owner, int target, int tick) {}

   public boolean observeOwnerHit(int owner, int target, int tick, boolean received) {
      OwnerHit previous = received ? incoming : outgoing;
      if (previous != null && previous.owner == owner && previous.target == target && previous.tick == tick) return false;
      OwnerHit hit = new OwnerHit(owner, target, tick);
      if (received) incoming = hit;
      else outgoing = hit;
      return true;
   }

   private static final class Threat {
      final UUID id;
      long until;
      // 反击、协助主人或外部明确指定的目标均可在关闭主动攻击后保留。
      boolean reactive;
      boolean intentOnly;
      int idleTicks;

      Threat(UUID id, long until, boolean reactive) {
         this.id = id;
         this.until = until;
         this.reactive = reactive;
      }
   }

   public static boolean inRange(double distanceSqr) {
      return distanceSqr <= PURSUIT_RANGE * PURSUIT_RANGE;
   }

   public static boolean recentHit(int tick, int hitTick) {
      int age = tick - hitTick;
      return age >= 0 && age < MEMORY_TICKS;
   }

   /** 作战时允许飞到敌人另一侧环绕，避免刚传送回去又冲出跟随距离。 */
   public static double returnDistance(double followLimit, double ownerToTarget, double orbitRadius) {
      return Math.max(followLimit, ownerToTarget + orbitRadius + 2.0);
   }

   public void remember(UUID id, long now, boolean reactive) {
      Threat current = threats.peekFirst();
      if (current != null && current.id.equals(id)) {
         if (reactive) current.intentOnly = false;
         current.reactive = reactive || (current.reactive && now <= current.until);
         current.until = now + MEMORY_TICKS;
         return;
      }
      boolean wasReactive = isReactive(id, now);
      boolean wasGuard = !reactive && wasReactive && isGuardTarget(id);
      forget(id);
      if (threats.size() == MAX_TARGETS) threats.removeLast();
      Threat threat = new Threat(id, now + MEMORY_TICKS, reactive || wasReactive);
      threat.intentOnly = wasGuard;
      threats.addFirst(threat);
   }

   /** 只有主动识别攻击意图时标记，受击、主人出手或明确指定目标后沿用原反击规则。 */
   public void markGuardTarget(UUID id) {
      Threat current = threats.peekFirst();
      if (current != null && current.reactive && current.id.equals(id)) {
         current.intentOnly = true;
         current.idleTicks = 0;
      }
   }

   public boolean isGuardTarget(UUID id) {
      Threat current = threats.peekFirst();
      if (current != null && current.id.equals(id)) return current.intentOnly;
      for (Threat threat : threats) {
         if (threat.id.equals(id)) return threat.intentOnly;
      }
      return false;
   }

   /** 允许怪物短暂清空目标或在主人与妖精间切换，连续两秒失去意图后才释放。 */
   public boolean keepGuardTarget(UUID id, boolean threatening, boolean engaged) {
      Threat current = threats.peekFirst();
      if (current == null || !current.id.equals(id) || !current.intentOnly) return true;
      if (engaged) current.intentOnly = false;
      if (threatening || engaged) current.idleTicks = 0;
      else if (++current.idleTicks >= 40) {
         threats.removeFirst();
         return false;
      }
      return true;
   }

   public boolean isReactive(UUID id, long now) {
      for (Threat threat : threats) {
         if (threat.id.equals(id)) return threat.reactive && now <= threat.until;
      }
      return false;
   }

   /** 从最近的目标开始检查。暂未加载的实体可在记忆过期前再次尝试。 */
   @Nullable
   public <T> T restore(long now, Function<UUID, T> lookup, Predicate<T> valid) {
      for (var it = threats.iterator(); it.hasNext();) {
         Threat threat = it.next();
         if (now > threat.until) {
            it.remove();
            continue;
         }
         T target = lookup.apply(threat.id);
         if (target == null) continue;
         if (valid.test(target)) return target;
         it.remove();
      }
      return null;
   }

   public void forget(UUID id) {
      threats.removeIf(threat -> threat.id.equals(id));
   }

   public void discardAutomatic() {
      threats.removeIf(threat -> !threat.reactive);
   }

   public void clear() {
      outgoing = incoming = null;
      threats.clear();
   }

   // 和原存档一样只持久化当前目标，打断它的短期反击历史只保存在内存中。
   void save(CompoundTag tag) {
      Threat current = threats.peekFirst();
      if (current != null) {
         tag.putString("AggroTarget", current.id.toString());
         tag.putLong("AggroTargetUntil", current.until);
         tag.putBoolean("AggroReactive", current.reactive);
         tag.putBoolean("AggroIntentOnly", current.intentOnly);
      }
   }

   void load(CompoundTag tag, boolean autoAttack) {
      clear();
      if (!tag.contains("AggroTarget", 8)) return;
      boolean reactive = tag.getBoolean("AggroReactive");
      if (!autoAttack && !reactive) return;
      try {
         Threat threat = new Threat(UUID.fromString(tag.getString("AggroTarget")), tag.getLong("AggroTargetUntil"), reactive);
         threat.intentOnly = reactive && tag.getBoolean("AggroIntentOnly");
         threats.addFirst(threat);
      } catch (IllegalArgumentException ignored) {
         // 损坏的 UUID 不应阻止妖精读档。
      }
   }
}
