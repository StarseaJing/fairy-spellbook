package cn.blockforge.generated.fairyspellbook.universal;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLEnvironment;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class VersionedMixins implements IMixinConfigPlugin {
    private IronVersion branch;

    @Override
    public void onLoad(String mixinPackage) {
        branch = mixinPackage.equals(IronVersion.IRON3.packageName + ".mixin") ? IronVersion.IRON3 : IronVersion.IRON4;
    }

    @Override
    public List<String> getMixins() {
        if (branch != IronVersion.installed()) return List.of();

        String resource = "META-INF/fairy_spellbook/" + branch.id + "-mixins.txt";
        try (var stream = getClass().getModule().getResourceAsStream(resource)) {
            if (stream == null) throw new IOException("Missing mixin list " + resource);
            var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
            return reader.lines().map(line -> line.split(" ", 2))
                .filter(entry -> entry[0].equals("BOTH") || entry[0].equals(FMLEnvironment.dist.name()))
                .map(entry -> entry[1]).toList();
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read Fairy Spellbook mixins for " + branch.id, error);
        }
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> own, Set<String> others) {}
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
