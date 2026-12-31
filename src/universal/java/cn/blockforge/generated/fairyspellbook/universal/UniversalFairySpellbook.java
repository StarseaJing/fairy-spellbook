package cn.blockforge.generated.fairyspellbook.universal;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.Properties;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod("fairy_spellbook")
public final class UniversalFairySpellbook {
    public UniversalFairySpellbook(IEventBus modBus, ModContainer container) {
        IronVersion version = IronVersion.installed();
        if (version == IronVersion.IRON4 && !ModList.get().isLoaded("skillcasting")) {
            throw new IllegalStateException("Fairy Spellbook requires Skillcasting 1.0.0 or later with Iron's Spells 'n Spellbooks 4.x");
        }

        try {
            ClassLoader loader = getClass().getClassLoader();
            var implementation = Class.forName(version.packageName + ".FairySpellbook", true, loader);
            implementation.getConstructor(IEventBus.class, ModContainer.class).newInstance(modBus, container);

            Properties subscribers = new Properties();
            String resource = "META-INF/fairy_spellbook/" + version.id + "-subscribers.properties";
            try (var stream = getClass().getModule().getResourceAsStream(resource)) {
                if (stream == null) throw new IOException("Missing subscriber list " + resource);
                subscribers.load(stream);
            }
            for (String name : subscribers.stringPropertyNames().stream().sorted().toList()) {
                String[] sides = subscribers.getProperty(name).split(",");
                if (!Arrays.asList(sides).contains(FMLEnvironment.dist.name())) continue;

                for (var method : Class.forName(name, true, loader).getDeclaredMethods()) {
                    if (!Modifier.isStatic(method.getModifiers()) || !method.isAnnotationPresent(SubscribeEvent.class)) continue;
                    var event = method.getParameterTypes()[0];
                    IEventBus bus = IModBusEvent.class.isAssignableFrom(event) ? modBus : NeoForge.EVENT_BUS;
                    bus.register(method);
                }
            }
        } catch (ReflectiveOperationException | IOException error) {
            throw new IllegalStateException("Failed to initialize Fairy Spellbook for " + version.id, error);
        }
        LogUtils.getLogger().info("Fairy Spellbook selected {} compatibility", version.id);
    }
}
