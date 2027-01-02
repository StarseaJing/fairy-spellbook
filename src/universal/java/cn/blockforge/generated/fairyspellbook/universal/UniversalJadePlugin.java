package cn.blockforge.generated.fairyspellbook.universal;

import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/** 通用包仅暴露一个 Jade 入口，避免加载不匹配的铁魔法实体或重复注册同一行。 */
@WailaPlugin
public final class UniversalJadePlugin implements IWailaPlugin {
    @Override
    public void registerClient(IWailaClientRegistration registration) {
        String name = IronVersion.installed().packageName + ".compat.jade.FairyJadePlugin";
        try {
            var plugin = Class.forName(name, true, getClass().getClassLoader()).asSubclass(IWailaPlugin.class);
            plugin.getConstructor().newInstance().registerClient(registration);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Failed to load Jade provider " + name, error);
        }
    }
}
