package com.modreloader;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

public final class ModHotReloader {
    private static final Set<String> RUNTIME_LOADED_MODS = Collections.synchronizedSet(new HashSet<>());
    private static final List<URLClassLoader> ACTIVE_CLASSLOADERS = Collections.synchronizedList(new ArrayList<>());

    private ModHotReloader() {
    }

    public record ModEntryStatus(String modId, String displayName, String detail) {
    }

    public record ReloadResult(
            List<ModEntryStatus> loaded,
            List<ModEntryStatus> restartRequired,
            List<ModEntryStatus> failed,
            int alreadyLoadedCount
    ) {
    }

    public static ReloadResult reloadNewMods() {
        List<ModEntryStatus> loaded = new ArrayList<>();
        List<ModEntryStatus> restartRequired = new ArrayList<>();
        List<ModEntryStatus> failed = new ArrayList<>();
        int alreadyLoadedCount = 0;

        Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
        if (!Files.isDirectory(modsDir)) {
            return new ReloadResult(loaded, restartRequired, failed, 0);
        }

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDir, "*.jar")) {
            for (Path jarPath : stream) {
                if (!Files.isRegularFile(jarPath)) {
                    continue;
                }

                try (JarFile jarFile = new JarFile(jarPath.toFile())) {
                    JarEntry modJsonEntry = jarFile.getJarEntry("fabric.mod.json");
                    if (modJsonEntry == null) {
                        continue;
                    }

                    JsonObject modJson;
                    try (InputStreamReader reader = new InputStreamReader(
                            jarFile.getInputStream(modJsonEntry), StandardCharsets.UTF_8)) {
                        modJson = JsonParser.parseReader(reader).getAsJsonObject();
                    }

                    String modId = modJson.has("id") ? modJson.get("id").getAsString() : jarPath.getFileName().toString();
                    String displayName = modJson.has("name") ? modJson.get("name").getAsString() : modId;

                    if (FabricLoader.getInstance().isModLoaded(modId) || RUNTIME_LOADED_MODS.contains(modId)) {
                        alreadyLoadedCount++;
                        continue;
                    }

                    boolean hasMixins = modJson.has("mixins") && modJson.get("mixins").isJsonArray()
                            && !modJson.getAsJsonArray("mixins").isEmpty();
                    boolean hasAccessWidener = modJson.has("accessWidener");

                    if (hasMixins || hasAccessWidener) {
                        restartRequired.add(new ModEntryStatus(
                                modId,
                                displayName,
                                "Uses Mixins or Access Widener (requires game restart)"
                        ));
                        continue;
                    }

                    URL jarUrl = jarPath.toUri().toURL();
                    URLClassLoader modClassLoader = new URLClassLoader(
                            new URL[]{jarUrl},
                            ModHotReloader.class.getClassLoader()
                    );

                    int invokedEntrypoints = 0;
                    if (modJson.has("entrypoints") && modJson.get("entrypoints").isJsonObject()) {
                        JsonObject entrypoints = modJson.getAsJsonObject("entrypoints");
                        invokedEntrypoints += invokeEntrypoints(entrypoints, "main", modClassLoader, ModInitializer.class,
                                mod -> ((ModInitializer) mod).onInitialize());
                        invokedEntrypoints += invokeEntrypoints(entrypoints, "client", modClassLoader, ClientModInitializer.class,
                                mod -> ((ClientModInitializer) mod).onInitializeClient());
                    }

                    ACTIVE_CLASSLOADERS.add(modClassLoader);
                    RUNTIME_LOADED_MODS.add(modId);
                    loaded.add(new ModEntryStatus(
                            modId,
                            displayName,
                            "Loaded at runtime (" + invokedEntrypoints + " entrypoint(s))"
                    ));
                    ModReloaderClient.LOGGER.info("Hot-loaded mod '{}' ({}) from {}", displayName, modId, jarPath.getFileName());
                } catch (Throwable t) {
                    String fileName = jarPath.getFileName().toString();
                    ModReloaderClient.LOGGER.warn("Failed to hot-load {}: {}", fileName, t.getMessage(), t);
                    failed.add(new ModEntryStatus(
                            fileName,
                            fileName,
                            t.getClass().getSimpleName() + ": " + (t.getMessage() != null ? t.getMessage() : "See latest.log")
                    ));
                }
            }
        } catch (Exception e) {
            ModReloaderClient.LOGGER.error("Error scanning mods directory: {}", modsDir, e);
            failed.add(new ModEntryStatus("mods-dir", "mods/", e.getMessage()));
        }

        return new ReloadResult(loaded, restartRequired, failed, alreadyLoadedCount);
    }

    @FunctionalInterface
    private interface EntrypointInvoker {
        void invoke(Object instance) throws Exception;
    }

    private static int invokeEntrypoints(
            JsonObject entrypoints,
            String key,
            ClassLoader classLoader,
            Class<?> expectedType,
            EntrypointInvoker invoker
    ) throws Exception {
        if (!entrypoints.has(key) || !entrypoints.get(key).isJsonArray()) {
            return 0;
        }
        int count = 0;
        JsonArray list = entrypoints.getAsJsonArray(key);
        for (JsonElement element : list) {
            String className = element.isJsonObject()
                    ? element.getAsJsonObject().get("value").getAsString()
                    : element.getAsString();
            Class<?> clazz = Class.forName(className, true, classLoader);
            if (expectedType.isAssignableFrom(clazz)) {
                Object instance = clazz.getDeclaredConstructor().newInstance();
                invoker.invoke(instance);
                count++;
            }
        }
        return count;
    }
}
