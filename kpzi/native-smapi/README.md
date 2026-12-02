# Kpzi with embedded SMAPI

This ARM64 build combines the existing Kotlin app with the GPL-3.0 SMAPILoader 1.1.7 runtime. Kpzi imports a SMAPI Android ZIP into private storage. The internal game activity uses that ZIP, the existing Kpzi Mods directory, and the game installed on the device.

The build uses the SMAPILoader commit `70a24783e3d73b62144afb7076d95920435ad4ba`. Prepare .NET 9 with its Android workload. The build packages and verifies the compatible Mono runtime from the pinned SMAPILoader tree. Install Android SDK platforms 35 and 36.1, SDK Build Tools 35 or newer, Gradle 9.3.1, JDK 17 and JDK 21. The build takes its game references from a separate local directory. The packaged MonoGame framework matches the binary in the upstream 1.1.7 release. The Stardew Valley assemblies and game content are read from the installed game at runtime. [SMAPILoader build documentation](https://github.com/NRTnarathip/SMAPILoader/blob/master/docs/building.md)

Set `ANDROID_HOME`, `KPZI_JDK17`, `KPZI_JDK21` and `KPZI_KEYSTORE` before running the build.

```bash
bash native-smapi/build.sh /path/to/SMAPILoader /path/to/local-game-refs /path/to/kpzi.apk
```

Use the existing Kpzi signing key when building an update. Keep the local game reference files and signing key outside the source distribution.
