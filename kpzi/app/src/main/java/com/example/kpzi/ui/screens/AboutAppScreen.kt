// SPDX-License-Identifier: GPL-3.0-only
// Kpzi Mod Manager — tr("เกี่ยวกับแอป", "About the app") (about, credits, licences). Added in 1.0.10.
package com.example.kpzi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.kpzi.ui.components.IosSquircleIcon
import com.example.kpzi.ui.components.KpziCard
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors

/** One bundled licence text in assets/licenses. */
data class BundledLicense(val id: String, val title: String, val asset: String)

val BundledLicenses = listOf(
    BundledLicense("GPL-3.0", "GNU General Public License v3.0", "licenses/GPL-3.0.txt"),
    BundledLicense("LGPL-3.0", "GNU Lesser General Public License v3.0", "licenses/LGPL-3.0.txt"),
    BundledLicense("LGPL-2.1", "GNU Lesser General Public License v2.1", "licenses/LGPL-2.1.txt"),
    BundledLicense("Apache-2.0", "Apache License 2.0", "licenses/Apache-2.0.txt"),
    BundledLicense("MIT", "MIT License", "licenses/MIT.txt"),
    BundledLicense("MS-PL", "Microsoft Public License", "licenses/MS-PL.txt"),
    BundledLicense("BSD-3-Clause", "BSD 3-Clause License", "licenses/BSD-3-Clause.txt"),
    BundledLicense("BSD-2-Clause", "BSD 2-Clause License", "licenses/BSD-2-Clause.txt"),
    BundledLicense("OFL-1.1", "SIL Open Font License 1.1", "licenses/OFL-1.1.txt"),
)

data class ThirdPartyLib(val name: String, val owner: String, val license: String)

/** Everything packaged inside the APK besides our own code. Keep in sync with NOTICE.md. */
val ThirdPartyLibs = listOf(
    ThirdPartyLib("SMAPILoader (ตัวเปิดเกม)", "NRTnarathip", "GPL-3.0"),
    ThirdPartyLib("Harmony", "Andreas Pardeike", "MIT"),
    ThirdPartyLib("MonoMod", "0x0ade และผู้ร่วมพัฒนา", "MIT"),
    ThirdPartyLib("Mono.Cecil 0.11.5", "Jb Evain", "MIT"),
    ThirdPartyLib(".NET for Android / Mono runtime", ".NET Foundation", "MIT"),
    ThirdPartyLib("AssemblyStore reader", ".NET Foundation", "MIT"),
    ThirdPartyLib("MonoGame.Framework", "MonoGame Team", "MS-PL"),
    ThirdPartyLib("Newtonsoft.Json 13.0.3", "James Newton-King", "MIT"),
    ThirdPartyLib("Octokit 13.0.1", "GitHub", "MIT"),
    ThirdPartyLib("SkiaSharp 2.88.9", "Microsoft", "MIT"),
    ThirdPartyLib("Skia", "Google", "BSD-3-Clause"),
    ThirdPartyLib("Xamarin.Essentials / Xamarin.AndroidX", "Microsoft", "MIT"),
    ThirdPartyLib("OpenAL Soft 1.16.0", "Chris Robinson (kcat)", "LGPL-2.1"),
    ThirdPartyLib("LWJGL (LZ4 binding)", "LWJGL", "BSD-3-Clause"),
    ThirdPartyLib("LZ4", "Yann Collet", "BSD-2-Clause"),
    ThirdPartyLib("stb_image_write", "Sean Barrett", "MIT"),
    ThirdPartyLib("Kotlin / kotlinx.coroutines", "JetBrains", "Apache-2.0"),
    ThirdPartyLib("AndroidX, Jetpack Compose, Room, Navigation, DataStore", "Google / AOSP", "Apache-2.0"),
    ThirdPartyLib("Material Icons", "Google", "Apache-2.0"),
    ThirdPartyLib("OkHttp, Okio, Retrofit, Moshi", "Square", "Apache-2.0"),
    ThirdPartyLib("Coil 2.7.0", "Coil Contributors", "Apache-2.0"),
    ThirdPartyLib("zip4j 2.11.5", "Srikanth Reddy Lingala", "Apache-2.0"),
    ThirdPartyLib("ZXing core 3.5.3", "ZXing authors", "Apache-2.0"),
    ThirdPartyLib("ฟอนต์ Anuphan, Sarabun", "Cadson Demak", "OFL-1.1"),
    ThirdPartyLib("ฟอนต์ Noto Sans Thai", "The Noto Project Authors", "OFL-1.1"),
    ThirdPartyLib("ฟอนต์ JetBrains Mono", "JetBrains", "OFL-1.1"),
)

/** App version, credits, and bundled license texts. */
@Composable
fun AboutAppScreen(
    onBack: () -> Unit,
    versionName: String = BuildConfig.VERSION_NAME,
    versionCode: Int = BuildConfig.VERSION_CODE,
    initialLicense: String? = null,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    modifier: Modifier = Modifier,
) {
    var openLicense by rememberSaveable { mutableStateOf(initialLicense) }
    val license = BundledLicenses.firstOrNull { it.id == openLicense }
    if (license != null) {
        BackHandler { openLicense = null }
        LicenseTextPage(license, onBack = { openLicense = null }, modifier = modifier)
        return
    }
    BackHandler(onBack = onBack)
    val ext = LocalKpziColors.current
    val uri = LocalUriHandler.current
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("about_screen")) {
        AboutTopBar(tr("เกี่ยวกับแอป", "About the app"), onBack)
        val listState = rememberLazyListState(initialScrollIndex, initialScrollOffset)
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                KpziCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IosSquircleIcon(Icons.Rounded.Extension, ext.accentContainer, ext.accent, size = 52.dp, iconSize = 28.dp, cornerRadius = 14.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Kpzi Mod Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(tr("เวอร์ชัน $versionName (versionCode $versionCode)", "Version $versionName (build $versionCode)"), style = MaterialTheme.typography.bodySmall, color = ext.mutedText)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Pill("GPL-3.0", ext.successContainer, ext.success)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr("Kpzi Mod Manager เป็นซอฟต์แวร์เสรี GPL-3.0 คุณมีสิทธิ์ใช้งาน ศึกษา แก้ไข และแจกจ่ายต่อได้ ภายใต้เงื่อนไขของ GNU General Public License เวอร์ชัน 3", "Kpzi Mod Manager is free software. You may use, study, modify, and redistribute it under the GNU General Public License version 3."),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(8.dp))
                    LinkRow(Icons.Rounded.Gavel, tr("อ่านสัญญาอนุญาต GPL-3.0 ฉบับเต็ม", "Read the GPL-3.0 license")) { openLicense = "GPL-3.0" }
                }
            }

            item { SectionLabel(tr("เครดิต", "Credits")) }
            item {
                CreditCard(
                    title = "SMAPI",
                    owner = "Pathoschild",
                    license = "LGPL-3.0",
                    body = "ตัวโหลดมอด Stardew Valley ที่มอดเกือบทุกตัวใช้ ข้อความ SMAPI บนหน้าแรกของเกมมาจากตัวนี้ แอปนี้ไม่ได้ฝัง SMAPI มาในตัว ผู้ใช้นำเข้าไฟล์ SMAPI Android เอง",
                    url = "https://github.com/Pathoschild/SMAPI",
                    onLicense = { openLicense = "LGPL-3.0" },
                )
            }
            item {
                CreditCard(
                    title = "SMAPI-Android-1.6",
                    owner = "NRTnarathip",
                    license = "LGPL-3.0",
                    body = "SMAPI รุ่นที่พอร์ตมาให้เล่นบน Android",
                    url = "https://github.com/NRTnarathip/SMAPI-Android-1.6",
                    onLicense = { openLicense = "LGPL-3.0" },
                )
            }
            item {
                CreditCard(
                    title = "SMAPILoader (SMAPI Launcher)",
                    owner = "NRTnarathip",
                    license = "GPL-3.0",
                    body = "ตัวเปิดเกมที่แอปนี้ต่อยอดมา (commit 70a2478)",
                    url = "https://github.com/NRTnarathip/SMAPILoader",
                    onLicense = { openLicense = "GPL-3.0" },
                )
            }

            item { SectionLabel("ไลบรารีที่ใช้ในแอป") }
            item {
                KpziCard(Modifier.fillMaxWidth()) {
                    ThirdPartyLibs.forEachIndexed { i, lib ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = ext.border)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(lib.name, style = MaterialTheme.typography.bodyMedium)
                                Text(lib.owner, style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                            }
                            Text(
                                lib.license,
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.accent,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { openLicense = lib.license }.padding(horizontal = 6.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            item { SectionLabel("สัญญาอนุญาตฉบับเต็ม (อ่านได้แบบออฟไลน์)") }
            item {
                KpziCard(Modifier.fillMaxWidth().testTag("about_licenses")) {
                    BundledLicenses.forEachIndexed { i, l ->
                        if (i > 0) HorizontalDivider(Modifier.padding(vertical = 4.dp), color = ext.border)
                        LinkRow(Icons.Rounded.Description, "${l.id} · ${l.title}") { openLicense = l.id }
                    }
                }
            }

            item {
                KpziCard(Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        IosSquircleIcon(Icons.Rounded.WarningAmber, ext.warningContainer, ext.warning)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("ไม่มีการรับประกัน", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "โปรแกรมนี้แจกจ่ายโดยหวังว่าจะเป็นประโยชน์ แต่ไม่มีการรับประกันใดๆ ทั้งสิ้น รวมถึงการรับประกันโดยนัยด้านความเหมาะสมในการค้าหรือการใช้งานเฉพาะอย่าง ดูรายละเอียดในข้อ 15–16 ของ GPL-3.0",
                                style = MaterialTheme.typography.bodySmall, color = ext.mutedText,
                            )
                        }
                    }
                }
            }
            item {
                KpziCard(Modifier.fillMaxWidth().testTag("about_stardew")) {
                    Row(verticalAlignment = Alignment.Top) {
                        IosSquircleIcon(Icons.Rounded.SportsEsports, ext.infoContainer, ext.info)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Stardew Valley © ConcernedApe — แอปนี้ไม่ใช่แอปทางการ ไม่มีไฟล์เกมแจก", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "ต้องซื้อและติดตั้งเกมจาก Google Play เอง แอปอ่านไฟล์เกมจากเครื่องของคุณเท่านั้น ไม่เกี่ยวข้องกับ ConcernedApe หรือผู้พัฒนา SMAPI",
                                style = MaterialTheme.typography.bodySmall, color = ext.mutedText,
                            )
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Favorite, null, tint = ext.mutedText, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("ขอบคุณชุมชนมอด Stardew Valley ทุกคน", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
                }
            }
        }
    }
}

@Composable
private fun AboutTopBar(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.testTag("about_back")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "กลับ")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = LocalKpziColors.current.mutedText, modifier = Modifier.padding(start = 6.dp, top = 2.dp))
}

@Composable
private fun Pill(text: String, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 3.dp)) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun LinkRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    val ext = LocalKpziColors.current
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = ext.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ext.mutedText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun CreditCard(title: String, owner: String, license: String, body: String, url: String, onLicense: () -> Unit) {
    val ext = LocalKpziColors.current
    val uri = LocalUriHandler.current
    KpziCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IosSquircleIcon(Icons.Rounded.Code, ext.accentContainer, ext.accent)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("โดย $owner", style = MaterialTheme.typography.labelSmall, color = ext.mutedText)
            }
            Box(Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onLicense)) { Pill(license, ext.infoContainer, ext.info) }
        }
        Spacer(Modifier.height(8.dp))
        Text(body, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { uri.openUri(url) }.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = ext.accent, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(url.removePrefix("https://"), style = MaterialTheme.typography.labelMedium, color = ext.accent)
        }
    }
}

@Composable
private fun LicenseTextPage(license: BundledLicense, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val paragraphs = remember(license.asset) {
        runCatching { ctx.assets.open(license.asset).bufferedReader().use { it.readText() } }
            .getOrElse { "อ่านไฟล์สัญญาอนุญาตไม่สำเร็จ: ${license.asset}" }
            .replace("\r", "")
            .split(Regex("\\n\\s*\\n"))
            .map(::reflowParagraph)
            .filter { it.isNotBlank() }
    }
    val ext = LocalKpziColors.current
    Column(modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).testTag("license_viewer")) {
        AboutTopBar(license.id, onBack)
        Text(license.title, style = MaterialTheme.typography.bodySmall, color = ext.mutedText, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
        SelectionContainer {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(paragraphs) { p ->
                    Text(p, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

/** Joins hard-wrapped lines of a licence paragraph so it wraps to the screen; keeps centred headings as they are. */
internal fun reflowParagraph(paragraph: String): String {
    val lines = paragraph.trim('\n').lines()
    if (lines.isEmpty()) return ""
    if (lines.size <= 2 && lines.all { it.startsWith("        ") }) return lines.joinToString("\n") { it.trim() }
    return lines.joinToString(" ") { it.trim() }.replace(Regex(" {2,}"), " ")
}
