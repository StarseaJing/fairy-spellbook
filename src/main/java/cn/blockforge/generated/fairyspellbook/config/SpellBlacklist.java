package cn.blockforge.generated.fairyspellbook.config;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import javax.annotation.Nullable;

/** 配置加载时一次性编译规则，避免每个妖精每次读卷轴都重新编译正则。 */
record SpellBlacklist(Set<String> ids, List<Pattern> patterns) {
   static final List<String> DEFAULTS = List.of("irons_spellbooks:spectral_hammer");
   private static final String REGEX = "regex:";

   static SpellBlacklist compile(List<? extends String> entries) {
      Set<String> ids = new HashSet<>();
      List<Pattern> patterns = new ArrayList<>();
      for (String entry : entries) {
         String rule = entry.trim();
         if (rule.startsWith(REGEX)) {
            try {
               patterns.add(Pattern.compile(rule.substring(REGEX.length())));
            } catch (PatternSyntaxException ex) {
               LogUtils.getLogger().warn("Ignoring invalid casting.spellBlacklist rule '{}': {}", rule, ex.getDescription());
            }
         } else if (!rule.isEmpty()) {
            ids.add(rule);
         }
      }
      return new SpellBlacklist(Set.copyOf(ids), List.copyOf(patterns));
   }

   boolean matches(@Nullable String id) {
      if (id == null) {
         return false;
      }
      if (ids.contains(id)) {
         return true;
      }
      for (Pattern pattern : patterns) {
         if (pattern.matcher(id).matches()) {
            return true;
         }
      }
      return false;
   }
}
