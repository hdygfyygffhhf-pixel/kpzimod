# KPZI Mod Manager 1.0.51 notices

The Android app is licensed under the **GNU General Public License v3.0 only** (see `LICENSE`).
The corresponding Android ARM64 APK is available from the [KPZI Mod Manager v1.0.51 GitHub release](https://github.com/hdygfyygffhhf-pixel/kpzimod/releases/tag/v1.0.51).
Project and external service credits are listed in [CREDITS.md](CREDITS.md).

Stardew Valley © ConcernedApe. Kpzi Mod Manager is unofficial and is not affiliated with or endorsed by
ConcernedApe or the SMAPI authors. Neither this archive nor the APK contains any Stardew Valley game files. The app reads
the game from the copy the user installed from Google Play.

This program comes with ABSOLUTELY NO WARRANTY, to the extent permitted by law (GPL-3.0 sections 15 and 16).

## Upstream projects

| Project | Author | Licence | Use in this app |
|---|---|---|---|
| [SMAPILoader / SMAPI Launcher](https://github.com/NRTnarathip/SMAPILoader), commit `70a24783e3d73b62144afb7076d95920435ad4ba` | NRTnarathip and contributors | GPL-3.0 | The app is built on it. The tree is in `SMAPILoader/`, unmodified, with its `LICENSE` and `README.md`. Kpzi applies its changes at build time with `kpzi/native-smapi/configure.py`; `MODIFICATIONS.md` lists them. |
| [SMAPI](https://github.com/Pathoschild/SMAPI) | Pathoschild and contributors | LGPL-3.0 | Mod loader. **Not bundled in the APK.** The user imports a SMAPI Android ZIP. The SMAPI credit text on the game's title screen comes from SMAPI and is unchanged. |
| [SMAPI-Android-1.6](https://github.com/NRTnarathip/SMAPI-Android-1.6) | NRTnarathip | LGPL-3.0 | The Android port of SMAPI that users import. Not bundled. |

## Third-party components inside the APK

| Component | Copyright / author | Licence | Licence text |
|---|---|---|---|
| Harmony (0Harmony.dll, from SMAPILoader `SharedLibs/`) | Andreas Pardeike | MIT | licenses/MIT.txt |
| MonoMod.* (from SMAPILoader `SharedLibs/`) | 0x0ade and contributors | MIT | licenses/MIT.txt |
| Custom Mono runtime `libmonosgen-2.0.so` (from SMAPILoader `SharedLibs/native`) | .NET Foundation and contributors; modified by NRTnarathip | MIT | licenses/MIT.txt |
| .NET for Android / Mono runtime and BCL | .NET Foundation and contributors | MIT | licenses/MIT.txt |
| AssemblyStore reader (`SMAPILoader/AssemblyStore`, from dotnet/android) | .NET Foundation | MIT | licenses/MIT.txt |
| Mono.Cecil 0.11.5 | Jb Evain | MIT | licenses/MIT.txt |
| Newtonsoft.Json 13.0.3 | James Newton-King | MIT | licenses/MIT.txt |
| Octokit 13.0.1 | GitHub, Inc. | MIT | licenses/MIT.txt |
| SkiaSharp 2.88.9 | Microsoft Corporation | MIT | licenses/MIT.txt |
| Skia (inside libSkiaSharp.so) | Google LLC | BSD-3-Clause | licenses/BSD-3-Clause.txt |
| Xamarin.Essentials 1.7.7, Xamarin.AndroidX.* bindings | Microsoft Corporation | MIT | licenses/MIT.txt |
| MonoGame.Framework (the build matching SMAPILoader 1.1.7) | MonoGame Team | MS-PL (portions MIT) | licenses/MS-PL.txt |
| OpenAL Soft 1.16.0 (`libopenal32.so`, from SMAPILoader `SMAPIGameLoader/libs`) | Chris Robinson and contributors | LGPL-2.1 | licenses/LGPL-2.1.txt. Upstream source: `third_party/openal-soft-1.16.0.tar.gz` |
| LWJGL LZ4 binding (`liblwjgl_lz4.so`) | Lightweight Java Game Library | BSD-3-Clause | licenses/BSD-3-Clause.txt |
| LZ4 | Yann Collet | BSD-2-Clause | licenses/BSD-2-Clause.txt |
| stb_image_write (`libstb_png_writer.so`) | Sean Barrett | MIT / public domain | licenses/MIT.txt |
| Kotlin standard library, kotlinx.coroutines | JetBrains s.r.o. and contributors | Apache-2.0 | licenses/Apache-2.0.txt |
| AndroidX (Activity, Core, Lifecycle, Navigation, Room, DataStore, SQLite), Jetpack Compose, Material 3, Material Icons, Accompanist | The Android Open Source Project / Google LLC | Apache-2.0 | licenses/Apache-2.0.txt |
| OkHttp 4, Okio, Retrofit 2.12, Moshi 1.15 | Square, Inc. | Apache-2.0 | licenses/Apache-2.0.txt |
| Coil 2.7.0 | Coil Contributors | Apache-2.0 | licenses/Apache-2.0.txt |
| zip4j 2.11.5 | Srikanth Reddy Lingala | Apache-2.0 | licenses/Apache-2.0.txt |
| ZXing core 3.5.3 | ZXing authors | Apache-2.0 | licenses/Apache-2.0.txt |
| Fonts: Anuphan, Sarabun (Cadson Demak), Noto Sans Thai (Noto Project), JetBrains Mono | Their respective project authors | SIL OFL-1.1 | licenses/OFL-1.1.txt |

## Kpzi's own code (GPL-3.0)
- `kpzi/`: the Android UI (Kotlin and Jetpack Compose) plus the build glue (`native-smapi/`).
- `KpziCoop/`: the SMAPI mod bundled as `app/src/main/res/raw/kpzicoop_dll.dll`.

Server-side code (co-op relay, kpzi-api) is not distributed. It is not part of this program and is not included.

The full licence texts are in `licenses/`. The app also bundles them, so they can be read offline in **Settings → เกี่ยวกับแอป**.
