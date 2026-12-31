package cn.blockforge.generated.fairyspellbook.universal;

import net.neoforged.fml.loading.LoadingModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

enum IronVersion {
    IRON3("iron3", "cn.blockforge.generated.fairyspellbook.iron3"),
    IRON4("iron4", "cn.blockforge.generated.fairyspellbook");

    private static final DefaultArtifactVersion IRON4_MIN = new DefaultArtifactVersion("1.21.1-4.0.0");
    final String id;
    final String packageName;

    IronVersion(String id, String packageName) {
        this.id = id;
        this.packageName = packageName;
    }

    static IronVersion installed() {
        var mod = LoadingModList.get().getMods().stream()
            .filter(entry -> entry.getModId().equals("irons_spellbooks"))
            .findFirst().orElseThrow(() -> new IllegalStateException("Fairy Spellbook requires Iron's Spells 'n Spellbooks"));
        return mod.getVersion().compareTo(IRON4_MIN) >= 0 ? IRON4 : IRON3;
    }
}
