package cn.blockforge.generated.fairyspellbook.packager;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

public final class UniversalJar {
    private static final String ROOT = "cn/blockforge/generated/fairyspellbook/";
    private static final String METADATA = "META-INF/neoforge.mods.toml";
    private static final String MIXINS = "fairy_spellbook.mixins.json";
    private static final String SUBSCRIBER = "Lnet/neoforged/fml/common/EventBusSubscriber;";
    private static final String JADE_PLUGIN = "Lsnownee/jade/api/WailaPlugin;";
    private static final String MOD = "Lnet/neoforged/fml/common/Mod;";
    private static final String MANIFEST = "META-INF/MANIFEST.MF";
    private static final String IRON3_RANGE = "[1.21.1-3.16.5,1.21.1-4.0.0)";
    private static final String IRON4_RANGE = "[1.21.1-4.0.0,1.21.1-5.0.0)";

    public static void main(String[] args) throws IOException {
        Path output = Path.of(args[3]);
        String version = args[4];
        Map<String, byte[]> contents = new TreeMap<>();
        var sharedResources = new TreeSet<String>();
        try (var modern = new ZipFile(args[1])) {
            String metadata = checkMetadata(modern, version, IRON4_RANGE);
            if (!metadata.contains("modId=\"skillcasting\"\ntype=\"required\"")) {
                throw new IOException("Iron 4 artifact must declare Skillcasting as required: " + modern.getName());
            }
            collect(contents, modern, "iron4", ROOT);
            for (var entry : modern.stream().toList()) {
                String name = entry.getName();
                boolean shared = isSharedResource(entry);
                if (shared) sharedResources.add(name);
                if (shared || name.equals(MANIFEST)) {
                    contents.put(name, modern.getInputStream(entry).readAllBytes());
                }
            }
            text(contents, METADATA, metadata.replace("config=\"fairy_spellbook.mixins.json\"",
                    "config=\"fairy_spellbook.iron3.mixins.json\"\n[[mixins]]\nconfig=\"fairy_spellbook.iron4.mixins.json\"")
                .replace(IRON4_RANGE, "[1.21.1-3.16.5,1.21.1-5.0.0)")
                .replace("modId=\"skillcasting\"\ntype=\"required\"", "modId=\"skillcasting\"\ntype=\"optional\""));
        }
        try (var legacy = new ZipFile(args[0])) {
            checkMetadata(legacy, version, IRON3_RANGE);
            collect(contents, legacy, "iron3", ROOT + "iron3/");
            for (var entry : legacy.stream().filter(UniversalJar::isSharedResource).toList()) {
                String name = entry.getName();
                if (!sharedResources.remove(name) || !Arrays.equals(contents.get(name), legacy.getInputStream(entry).readAllBytes())) {
                    throw new IOException("Resources differ between the variants: " + name);
                }
            }
            if (!sharedResources.isEmpty()) {
                throw new IOException("Resources missing from the Iron 3 variant: " + sharedResources);
            }
        }
        Path bootstrap = Path.of(args[2]);
        try (var files = Files.walk(bootstrap)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                contents.put(bootstrap.relativize(file).toString().replace('\\', '/'), Files.readAllBytes(file));
            }
        }
        Files.createDirectories(output.getParent());
        try (var zip = new ZipOutputStream(Files.newOutputStream(output))) {
            for (var entry : contents.entrySet()) {
                var member = new ZipEntry(entry.getKey());
                member.setTime(0);
                zip.putNextEntry(member);
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
    }

    private static String checkMetadata(ZipFile jar, String version, String ironRange) throws IOException {
        ZipEntry entry = jar.getEntry(METADATA);
        if (entry == null) throw new IOException("Missing NeoForge metadata: " + jar.getName());
        try (var stream = jar.getInputStream(entry)) {
            String metadata = new String(stream.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
            if (!metadata.lines().anyMatch(("version=\"" + version + "\"")::equals)
                || !metadata.contains("modId=\"irons_spellbooks\"\ntype=\"required\"\nversionRange=\"" + ironRange + "\"")) {
                throw new IOException("Expected Fairy Spellbook " + version + " for Iron's Spells " + ironRange + ": " + jar.getName());
            }
            return metadata;
        }
    }

    private static boolean isSharedResource(ZipEntry entry) {
        String name = entry.getName();
        return !entry.isDirectory() && !name.endsWith(".class") && !name.equals(METADATA) && !name.equals(MIXINS)
            && !name.equals(MANIFEST);
    }

    private static void collect(Map<String, byte[]> contents, ZipFile jar, String branch, String prefix) throws IOException {
        var remapper = new Remapper() {
            @Override
            public String map(String name) {
                return name.startsWith(ROOT) ? prefix + name.substring(ROOT.length()) : name;
            }
        };
        Map<String, String> subscribers = new TreeMap<>();
        for (var entry : jar.stream().filter(member -> member.getName().endsWith(".class")).toList()) {
            var node = new ClassNode(Opcodes.ASM9);
            var reader = new ClassReader(jar.getInputStream(entry));
            reader.accept(new ClassRemapper(node, remapper), 0);
            if (!node.name.startsWith(prefix)) throw new IOException("Unexpected class " + node.name);
            if (node.visibleAnnotations != null) {
                for (var annotation : node.visibleAnnotations) {
                    if (annotation.desc.equals(SUBSCRIBER)) {
                        subscribers.put(node.name.replace('/', '.'), subscriberSides(annotation));
                    }
                }
                node.visibleAnnotations.removeIf(annotation -> annotation.desc.equals(MOD)
                    || annotation.desc.equals(SUBSCRIBER) || annotation.desc.equals(JADE_PLUGIN));
            }
            var writer = new ClassWriter(0);
            node.accept(writer);
            if (contents.put(node.name + ".class", writer.toByteArray()) != null) throw new IOException("Duplicate class " + node.name);
        }
        var list = new StringBuilder();
        subscribers.forEach((name, route) -> list.append(name).append('=').append(route).append('\n'));
        text(contents, "META-INF/fairy_spellbook/" + branch + "-subscribers.properties", list.toString());

        try (var input = new InputStreamReader(jar.getInputStream(jar.getEntry(MIXINS)), StandardCharsets.UTF_8)) {
            JsonObject config = JsonParser.parseReader(input).getAsJsonObject();
            var mixins = new StringBuilder();
            appendMixins(mixins, config, "mixins", "BOTH");
            appendMixins(mixins, config, "client", "CLIENT");
            appendMixins(mixins, config, "server", "DEDICATED_SERVER");
            config.addProperty("package", prefix.replace('/', '.') + "mixin");
            config.addProperty("plugin", "cn.blockforge.generated.fairyspellbook.universal.VersionedMixins");
            text(contents, "fairy_spellbook." + branch + ".mixins.json", config.toString());
            text(contents, "META-INF/fairy_spellbook/" + branch + "-mixins.txt", mixins.toString());
        }
    }

    private static void appendMixins(StringBuilder output, JsonObject config, String key, String dist) {
        var names = config.remove(key);
        if (names == null) return;
        for (var name : names.getAsJsonArray()) {
            output.append(dist).append(' ').append(name.getAsString()).append('\n');
        }
    }

    private static String subscriberSides(AnnotationNode annotation) {
        List<String> sides = new ArrayList<>();
        if (annotation.values != null) {
            for (int i = 0; i < annotation.values.size(); i += 2) {
                String key = (String) annotation.values.get(i);
                Object value = annotation.values.get(i + 1);
                if (key.equals("value")) {
                    for (Object side : (List<?>) value) sides.add(((String[]) side)[1]);
                }
            }
        }
        return sides.isEmpty() ? "CLIENT,DEDICATED_SERVER" : String.join(",", sides);
    }

    private static void text(Map<String, byte[]> contents, String name, String value) {
        contents.put(name, value.getBytes(StandardCharsets.UTF_8));
    }
}
