# Mod Reloader (Minecraft 1.21.11 Fabric)

Adds a **Reload Mods** button to the Minecraft Main Menu (`TitleScreen`) so you can scan your `mods/` folder for newly dropped `.jar` files without closing the game.

## What It Does
- Adds a **Reload Mods** button in the bottom-left of the Minecraft Title Screen.
- Scans `<gameDir>/mods/*.jar` for newly added Fabric mods.
- Hot-loads compatible, mixin-free mods at runtime by invoking their `main` (`ModInitializer`) and `client` (`ClientModInitializer`) entrypoints in a child `URLClassLoader`, and reloads client resources (`client.reloadResources()`).
- Displays a **Mod Reload Results** screen and toast summarizing which mods loaded at runtime and which require a full game restart.

## Technical Limitations (Fabric & JVM)
Because of how Minecraft and Fabric Loader work on the JVM, **some mods still require a full restart**:
- **Mixins & Access Wideners**: Mods declaring `mixins` or `accessWidener` in `fabric.mod.json` modify Minecraft classes during initial classloading; the JVM cannot retroactively apply those bytecode transformations to already-loaded classes without restarting.
- **Frozen Registries**: Minecraft freezes game registries (`Registries` / `BuiltInRegistries`) during startup, so mods that register new blocks, items, entities, or game rules at initialization time will fail to register after startup and are flagged in the results screen.

## Building

### GitHub Actions (Included)
Push this repository to GitHub. The workflow at `.github/workflows/build.yml` automatically builds the mod with JDK 21 and Gradle 8.14 and uploads the compiled `.jar` as a workflow artifact.

### Local Build
Requires **JDK 21** and **Gradle 8.14** (or a generated Gradle wrapper):
```bash
gradle build
```
The compiled mod JAR will be in `build/libs/mod-reloader-1.0.0.jar`.
