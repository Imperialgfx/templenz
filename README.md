# Temple.nz

> **Join the Discord: https://discord.gg/rCyzRjas8K**
> Future Temple projects will be posted there.

Temple.nz is a Fabric client mod for Minecraft, now fully open source. It supports three Minecraft versions from one codebase:

| Minecraft | Java | Download |
|-----------|------|----------|
| 1.21.11   | 21   | [Releases](https://github.com/Imperialgfx/templenz/releases) |
| 26.2      | 25   | [Releases](https://github.com/Imperialgfx/templenz/releases) |
| 26.3      | 25   | [Releases](https://github.com/Imperialgfx/templenz/releases) |

## Installing

1. Install [Fabric Loader](https://fabricmc.net/use/) 0.19.5 or newer for your Minecraft version.
2. Download [Fabric API](https://modrinth.com/mod/fabric-api) for the same version.
3. Download the Temple jar for your version from the [releases page](https://github.com/Imperialgfx/templenz/releases).
4. Put both jars in your `.minecraft/mods` folder and launch the Fabric profile.

## Building from source

### Requirements

- **JDK 25** for 26.2 and 26.3
- **JDK 21** as well if you build or run 1.21.11
- An internet connection on the first build (Minecraft and Fabric are downloaded from `maven.fabricmc.net`)

### Build

```sh
./gradlew :26.2:build      # one version
./gradlew :26.3:build
./gradlew :1.21.11:build
./gradlew build            # all three
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

The jars are written to `versions/<minecraft version>/build/libs/`.

### Run in development

```sh
./gradlew :26.2:runClient
./gradlew :26.2:runClient -Pworld="New World"   # load straight into a save
```

### Tests

```sh
./gradlew :26.2:test
```

## How multi-version works

The project uses [Stonecutter](https://stonecutter.kikugie.dev/) to build every Minecraft version from one source tree. The code in `src/` is written against **26.2**. Differences for other versions are handled in three ways:

- **`//? if` blocks** in the source. Code for the inactive versions sits commented out underneath.
- **String replacements** in `build.gradle` for classes and methods that were renamed between versions.
- **Shims** in `src/shim-1.21.11` that provide newer APIs on 1.21.11.

To edit version-specific code directly, switch the active version first, and switch back to 26.2 before committing:

```sh
./gradlew "Set active project to 1.21.11"
./gradlew "Set active project to 26.2"
```

## Project layout

| Path | Contents |
|------|----------|
| `src/main` | Core framework with no Minecraft dependency: modules, settings, config, events, commands |
| `src/client` | The mod itself: modules, mixins, rendering, shaders, GUI and HUD |
| `src/client/java/nz/temple/client/TempleNzClient.java` | Entrypoint. Every module is registered here |
| `src/test` | JUnit tests for the logic in `src/main` |
| `src/shim-1.21.11` | Compatibility shims for 1.21.11 |
| `src/compileStubs` | Compile-only Baritone stubs for the optional Baritone integration |
| `versions/` | Per-version Gradle properties |

## License

Released under the [MIT License](LICENSE). Bundled third-party licenses are in [`licenses/`](licenses).
