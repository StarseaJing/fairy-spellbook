package cn.blockforge.generated.fairyspellbook;

import cn.blockforge.generated.fairyspellbook.entity.CirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedCirnoEntity;
import cn.blockforge.generated.fairyspellbook.entity.SummonedFairyEntity;
import cn.blockforge.generated.fairyspellbook.entity.TamableFairyEntity;
import io.redspace.ironsspellbooks.entity.mobs.IMagicSummon;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StandaloneTest {
   @Test void onlyTemporaryEntitiesImplementIronSummonRecall() {
      assertTrue(IMagicSummon.class.isAssignableFrom(SummonedFairyEntity.class));
      assertTrue(IMagicSummon.class.isAssignableFrom(SummonedCirnoEntity.class));
      assertFalse(IMagicSummon.class.isAssignableFrom(TamableFairyEntity.class));
      assertFalse(IMagicSummon.class.isAssignableFrom(CirnoEntity.class));
   }

   @Test void allProductionClassesLinkWithoutTheFormerDependency() throws Exception {
      ClassLoader loader = getClass().getClassLoader();
      assertNull(loader.getResource("com/github/yimeng261/maidspell/Config.class"));
      Path classes = Path.of(FairySpellbook.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      try (var paths = Files.walk(classes.resolve("cn/blockforge/generated/fairyspellbook"))) {
         var files = paths.filter(path -> path.toString().endsWith(".class")).toList();
         assertFalse(files.isEmpty());
         for (Path path : files) {
            String name = classes.relativize(path).toString().replace(java.io.File.separatorChar, '.');
            Class<?> type = Class.forName(name.substring(0, name.length() - 6), false, loader);
            type.getDeclaredFields();
            type.getDeclaredConstructors();
            type.getDeclaredMethods();
         }
      }
   }
}
