package cn.blockforge.generated.fairyspellbook.spell;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

/**
 * 原版会把同类增益原地合并，无法凭等级或图标区分来源。
 * 用本次歌唱独有的实例承接合并，另存一条不含歌唱的原版效果链，供停唱或实体卸载时恢复。
 */
final class SongEffect extends MobEffectInstance {
   private final Object session;
   private MobEffectInstance external;
   private int elapsed;

   private SongEffect(Object session, MobEffectInstance grant, MobEffectInstance external) {
      super(grant);
      this.session = session;
      this.external = external;
      // 先沿用较强的短效增益，过期后由原版隐藏效果链立即接回歌唱加成。
      if (external != null && external.getAmplifier() > grant.getAmplifier()) super.update(external);
   }

   static void grant(LivingEntity target, Object session, MobEffectInstance grant) {
      MobEffectInstance current = target.getEffect(grant.getEffect());
      if (current instanceof SongEffect active && active.session != session) {
         // 伙伴可能已换主人，新会话只继承原有的外部增益。
         remove(target, active.session, active);
         current = target.getEffect(grant.getEffect());
      }
      if (current != null && current.getAmplifier() >= grant.getAmplifier()
         && (current.isInfiniteDuration() || !grant.isInfiniteDuration() && current.getDuration() >= grant.getDuration())) return;

      if (current == null || current instanceof SongEffect) {
         target.addEffect(new SongEffect(session, grant, null));
      } else {
         // 保持原实例完整，避免第一次 addEffect 就把玩家原有的药水时长覆盖为无限。
         target.forceAddEffect(new SongEffect(session, grant, current), null);
      }
   }

   static void remove(LivingEntity target, Object session, MobEffectInstance effect) {
      if (!(effect instanceof SongEffect active) || active.session != session) return;
      MobEffectInstance remaining = active.remaining();
      if (target.removeEffect(active.getEffect()) && remaining != null) {
         target.addEffect(remaining);
      }
   }

   @Override
   public boolean update(MobEffectInstance incoming) {
      if (!(incoming instanceof SongEffect)) {
         // 即使夜视药水不能延长当前的无限夜视，停唱时也要保留这瓶药水剩下的时间。
         external = remaining();
         if (external == null) external = new MobEffectInstance(incoming);
         else external.update(incoming);
         elapsed = 0;
      }
      return super.update(incoming);
   }

   @Override
   public boolean tick(LivingEntity target, Runnable onChanged) {
      if (external != null) elapsed++;
      return super.tick(target, onChanged);
   }

   private MobEffectInstance remaining() {
      if (external == null || elapsed == 0) return external;
      // 同步扣除原版隐藏效果的时长，不能额外执行 tick，否则会重复治疗。
      CompoundTag root = (CompoundTag)external.save();
      String id = root.getString("id");
      CompoundTag next = root;
      while (true) {
         int left = FairyLivingSongManager.remainingNightVision(next.getInt("duration"), elapsed);
         next.putInt("duration", left);
         if (left == 0 && next == root) {
            if (!next.contains("hidden_effect", 10)) return null;
            root = next.getCompound("hidden_effect");
            root.putString("id", id);
            next = root;
         } else if (next.contains("hidden_effect", 10)) {
            next = next.getCompound("hidden_effect");
         } else {
            return MobEffectInstance.load(root);
         }
      }
   }

   /** 会话不会随区块保存，故只保存原有增益。无原有效果时让它在加载后自然过期。 */
   @Override
   public Tag save() {
      MobEffectInstance other = remaining();
      return (other != null ? other : new MobEffectInstance(getEffect(), 0)).save();
   }
}
