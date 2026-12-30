# Samidare 0.1.9 | NeoForge 26.1

![Samidare City](src/readme/streetscape-cover.webp)

Modern Japanese buildings, streets, shops and working fixtures for creative builders. [Download the release](https://github.com/Yagami-L1ghT/Samidare/releases/tag/v0.1.9) · [Changelog](CHANGELOG.md)

**Minecraft 26.1 · Java 25 · NeoForge 26.1.0.19-beta**

Use the same `samidare-0.1.9-neoforge-26.1.jar` on the server and clients. Back up worlds before upgrading. The optional `Samidare-LabPBR-0.1.9-26.1.zip` is for clients only. This port includes static trains, not Create integration.

## After School

Eight stationary two-wheelers, a mature Yoshino cherry, classroom vents and 143 terminal tips. Press **G** in the catalog to get started.

## Build

Set `JAVA_HOME` to a JDK 25 installation. With Python 3.11+ installed, run `python bootstrap.py` to prepare the Minecraft compile classpath from the NeoForge installer and fetch the media libraries. Then run `./gradlew build portCheck`. On Windows use `gradlew.bat`. The mod is written to `build/libs/`.

The code and assets are distributed under separate terms. See [LICENSE](LICENSE) and [asset terms](src/main/resources/META-INF/SAMIDARE-ASSETS.txt).
