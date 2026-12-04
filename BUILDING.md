# Build KPZI Mod Manager 1.0.57

The public Android ARM64 build combines the Kotlin Compose app with the pinned SMAPILoader .NET Android host.

## Requirements

- Linux x86-64, Python 3 and .NET 9 SDK with the Android workload.
- JDK 17 for .NET Android, JDK 21 for Gradle 9.3.1, and Android SDK platforms 35 and 36.1 with Build Tools 35 or newer.
- Local build references from your installed Android copy of Stardew Valley 1.6.15. The native build expects `MonoGame.Framework.dll`, `StardewValley.dll` and `StardewValley.GameData.dll` in a directory you supply.
- A local signing keystore. The native build script expects the standard Android debug keystore format. A build signed by your own key with the official package name can be installed on a device without that package. Android requires the existing signing key to update an installation in place.

## Build the app

Run from the repository root. Use the checked-in SMAPILoader tree or a checkout containing the pinned commit in [kpzi/native-smapi/README.md](kpzi/native-smapi/README.md).

```bash
export ANDROID_HOME=/path/to/android-sdk
export KPZI_JDK17=/path/to/jdk17
export KPZI_JDK21=/path/to/jdk21
export KPZI_GRADLE=/path/to/gradle-9.3.1/bin/gradle
export KPZI_KEYSTORE=/path/to/local-debug.keystore

bash kpzi/native-smapi/build.sh "$PWD/SMAPILoader" /path/to/game-refs "$PWD/kpzi-1.0.57-arm64.apk"
```

The build uses the checked-in Kpzi Co-op binary by default. To rebuild it, supply `StardewValley.dll`, `StardewValley.GameData.dll`, `MonoGame.Framework.dll`, `StardewModdingAPI.dll`, `xTile.dll`, `Mono.Android.dll` and `Java.Interop.dll` with the references expected by [KpziCoop.csproj](KpziCoop/KpziCoop.csproj).

```bash
dotnet build KpziCoop/KpziCoop.csproj -c Release -p:RefDir=/path/to/coop-refs
cp KpziCoop/bin/Release/net9.0/KpziCoop.dll kpzi/app/src/main/res/raw/kpzicoop_dll.dll
JAVA_HOME="$KPZI_JDK21" "$KPZI_GRADLE" -p kpzi :app:testDebugUnitTest
```


## Google Sign-In and Friends

For a build that uses Google Sign-In, register the release package
`com.aistudio.kpzimodmanager.svkpmz` and the release signing certificate
with the Firebase project, enable Google as an authentication provider, and
place the refreshed Android configuration at `kpzi/app/google-services.json`.
The matching client in the file must include a web OAuth client (type 3).
The native ARM64 build imports the Google Services resources from the Android module.

The current KPZI Firebase project uses the default Firestore database selected
by [`kpzi/firebase.json`](kpzi/firebase.json). The original `kpzi-24870`
project uses its existing named database. Install the profile, friendship,
and relay presence rules from
[`kpzi/firestore.rules`](kpzi/firestore.rules) in the selected database, merging
them with any deployed rules that other clients depend on. The packaged app
leaves its local features available when Firebase authentication is unavailable.
