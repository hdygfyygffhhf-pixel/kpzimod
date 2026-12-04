package com.example.kpzi.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import coil.compose.SubcomposeAsyncImage
import com.example.R
import com.example.kpzi.ui.auth.CloudProfileUiState
import com.example.kpzi.ui.auth.onGoogleSignInClicked
import com.example.kpzi.ui.components.StatusPill
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.isEnglishLanguage
import com.example.kpzi.ui.i18n.tr
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.LocalThemeState
import com.example.ui.theme.NotoSansThaiFontFamily
import com.google.firebase.auth.FirebaseUser

@Composable
fun GoogleAuthScreen(
    googleUser: FirebaseUser?,
    cloudProfileState: CloudProfileUiState,
    isAutoSigningIn: Boolean,
    appLanguage: AppLanguage,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onOpenNexusAccount: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = LocalKpziColors.current
    val themeState = LocalThemeState.current
    val isEnglish = isEnglishLanguage()

    var isInteractiveSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    val primaryColor = MaterialTheme.colorScheme.primary
    val accentColor = ext.accent
    val bgColor = MaterialTheme.colorScheme.background
    val emeraldIcon = if (ext.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val emeraldBg = if (ext.isDark) Color(0xFF133329) else Color(0xFFD1FAE5)
    val skyIcon = if (ext.isDark) Color(0xFF38BDF8) else Color(0xFF0284C7)
    val skyBg = if (ext.isDark) Color(0xFF132C3E) else Color(0xFFE0F2FE)
    val amberIcon = if (ext.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    val amberBg = if (ext.isDark) Color(0xFF3A2B12) else Color(0xFFFEF3C7)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = if (ext.isDark) 0.22f else 0.14f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.12f),
                        radius = size.width * 0.85f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (ext.isDark) 0.18f else 0.12f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.78f),
                        radius = size.width * 0.75f,
                    ),
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top bar: Back button + Language / Theme toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("auth_back_button"),
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = tr("ย้อนกลับ", "Back"),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Text(
                        text = tr("บัญชี Google", "Google Account"),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onToggleLanguage)
                            .testTag("auth_language_toggle"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = tr("สลับภาษา", "Switch Language"),
                                tint = skyIcon,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = appLanguage.shortCode,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.border),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("auth_theme_toggle"),
                    ) {
                        IconButton(onClick = themeState.toggleTheme) {
                            Icon(
                                imageVector = if (themeState.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = tr("สลับธีม", "Toggle Theme"),
                                tint = amberIcon,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Main Hero & Account Card
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.border),
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_farm_banner),
                                contentDescription = tr("ภาพประกอบฟาร์ม Stardew Valley", "Stardew Valley farm artwork"),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color(0x140A1208),
                                                Color(0x9E0B1209),
                                                Color(0xEB0B1209),
                                            ),
                                        ),
                                    ),
                            )

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xCC161B13),
                                border = BorderStroke(1.dp, Color(0x4DFFFFFF)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_mascot_chick),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape),
                                    )
                                    Text(
                                        text = if (googleUser != null) {
                                            tr("ซิงค์ออนไลน์แล้ว", "Cloud Connected")
                                        } else {
                                            tr("ใช้งานออฟไลน์ได้", "Offline Ready")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_app_icon),
                                    contentDescription = tr("ไอคอนแอป Kpzi", "Kpzi App Icon"),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .border(1.5.dp, Color(0x99FFFFFF), RoundedCornerShape(15.dp)),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = if (googleUser != null) {
                                            googleUser.displayName?.takeIf { it.isNotBlank() }
                                                ?: tr("เข้าสู่ระบบแล้ว", "Signed In")
                                        } else {
                                            tr("เข้าสู่ระบบด้วย Google", "Sign in with Google")
                                        },
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (googleUser != null) {
                                            googleUser.email ?: tr("เชื่อมต่อกับ Firebase เรียบร้อย", "Connected to Firebase")
                                        } else {
                                            tr(
                                                "ซิงค์โปรไฟล์ผู้เล่น หรือกลับไปเล่นแบบออฟไลน์ได้ตลอดเวลา",
                                                "Sync your profile or continue playing offline anytime",
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFE6EAE1),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        if (googleUser != null) {
                            val syncedProfile = (cloudProfileState as? CloudProfileUiState.Success)?.profile
                            val displayName = syncedProfile?.displayName?.takeIf { it.isNotBlank() }
                                ?: googleUser.displayName?.takeIf { it.isNotBlank() }
                                ?: googleUser.email?.substringBefore('@')
                                ?: tr("ผู้ใช้ Google", "Google User")
                            val initialChar = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "G"
                            val syncText = when (cloudProfileState) {
                                is CloudProfileUiState.Success -> tr("ซิงค์แล้ว", "Synced")
                                is CloudProfileUiState.Loading -> tr("กำลังซิงค์", "Syncing")
                                is CloudProfileUiState.Error -> tr("ออฟไลน์", "Offline")
                            }
                            val syncBg = when (cloudProfileState) {
                                is CloudProfileUiState.Success -> emeraldBg
                                is CloudProfileUiState.Loading -> skyBg
                                is CloudProfileUiState.Error -> amberBg
                            }
                            val syncFg = when (cloudProfileState) {
                                is CloudProfileUiState.Success -> emeraldIcon
                                is CloudProfileUiState.Loading -> skyIcon
                                is CloudProfileUiState.Error -> amberIcon
                            }

                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val photoUri = googleUser.photoUrl?.toString()
                                    if (!photoUri.isNullOrBlank()) {
                                        SubcomposeAsyncImage(
                                            model = photoUri,
                                            contentDescription = tr("รูปโปรไฟล์ Google", "Google profile photo"),
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape),
                                            error = {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = initialChar,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                }
                                            },
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = initialChar,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = googleUser.email ?: googleUser.uid,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ext.mutedText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    StatusPill(
                                        text = syncText,
                                        containerColor = syncBg,
                                        contentColor = syncFg,
                                    )
                                }

                                OutlinedButton(
                                    onClick = onSignOutGoogle,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, ext.error.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .testTag("auth_screen_sign_out_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = tr("ออกจากระบบ Google", "Sign Out of Google"),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                AuthFeatureRow(
                                    icon = Icons.Rounded.VerifiedUser,
                                    iconTint = emeraldIcon,
                                    badgeBg = emeraldBg,
                                    title = tr("ยืนยันตัวตนและซิงค์โปรไฟล์อย่างปลอดภัย", "Secure Profile Sync via Firebase"),
                                    subtitle = tr(
                                        "เข้าสู่ระบบครั้งเดียวด้วยบัญชี Google บนอุปกรณ์ของคุณ",
                                        "One-tap sign-in with your device Google account",
                                    ),
                                )
                                AuthFeatureRow(
                                    icon = Icons.Rounded.Explore,
                                    iconTint = skyIcon,
                                    badgeBg = skyBg,
                                    title = tr("ติดตั้งมอด Nexus & ตรวจความขัดแย้งอัตโนมัติ", "Nexus Catalog & Conflict Guard"),
                                    subtitle = tr(
                                        "สแกน manifest.json และดาวน์โหลดไฟล์มอดได้ทันที",
                                        "Automatic manifest scanning and safe ZIP installation",
                                    ),
                                )
                                AuthFeatureRow(
                                    icon = Icons.Rounded.Save,
                                    iconTint = amberIcon,
                                    badgeBg = amberBg,
                                    title = tr("เล่นและจัดการเซฟแบบออฟไลน์ได้เต็มรูปแบบ", "Full Offline Play & Save Backup"),
                                    subtitle = tr(
                                        "ไม่ล็อกอินก็ยังเปิดเกม จัดการมอด และสำรองเซฟได้ปกติ",
                                        "Launch games, manage mods, and back up saves even offline",
                                    ),
                                )
                            }
                        }
                    }
                }

                // Nexus Mods Account quick link card
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenNexusAccount)
                        .testTag("auth_open_nexus_account"),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.border),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(ext.accentContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = ext.onAccentContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("บัญชี Nexus Mods (API Key)", "Nexus Mods Account (API Key)"),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = tr("เชื่อมต่อ API Key สำหรับดาวน์โหลดมอดจากคลัง", "Connect API key for catalog mod downloads"),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.mutedText,
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = ext.mutedText,
                        )
                    }
                }

                // Inline Error Feedback Banner
                AnimatedVisibility(
                    visible = authError != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_auth_error_banner"),
                        shape = RoundedCornerShape(16.dp),
                        color = ext.errorContainer,
                        border = BorderStroke(1.dp, ext.error.copy(alpha = 0.45f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = ext.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = authError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.error,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { authError = null },
                                modifier = Modifier.minimumInteractiveComponentSize(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = tr("ปิดข้อความแจ้งเตือน", "Dismiss error"),
                                    tint = ext.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Bottom Action Area
            if (googleUser == null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val isBusy = isAutoSigningIn || isInteractiveSigningIn
                    val buttonContainer = Color(0xFFFFFFFF)
                    val buttonContent = Color(0xFF1F1F1F)

                    Button(
                        onClick = {
                            authError = null
                            isInteractiveSigningIn = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                isEnglish = isEnglish,
                                onAuthSuccess = {
                                    isInteractiveSigningIn = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isInteractiveSigningIn = false
                                    authError = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isInteractiveSigningIn = false
                                },
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = buttonContainer,
                            contentColor = buttonContent,
                            disabledContainerColor = buttonContainer.copy(alpha = 0.72f),
                            disabledContentColor = buttonContent.copy(alpha = 0.65f),
                        ),
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (ext.isDark) Color(0x33FFFFFF) else Color(0xFFDAD4C9),
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (isAutoSigningIn) {
                                    tr("กำลังตรวจสอบบัญชี Google...", "Checking Google session...")
                                } else {
                                    tr("กำลังเข้าสู่ระบบด้วย Google...", "Signing in with Google...")
                                },
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                            )
                        } else {
                            GoogleGMark(modifier = Modifier.size(22.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = tr("เข้าสู่ระบบด้วย Google", "Continue with Google"),
                                fontFamily = NotoSansThaiFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.5.sp,
                            )
                        }
                    }

                    Text(
                        text = tr(
                            "ยืนยันตัวตนผ่าน Google Credential Manager และ Firebase Authentication",
                            "Authenticated via Google Credential Manager & Firebase Authentication",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.mutedText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    iconTint: Color,
    badgeBg: Color,
    title: String,
    subtitle: String,
) {
    val ext = LocalKpziColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.mutedText,
            )
        }
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 82f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 35f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -8f,
            sweepAngle = 46f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
        val barPath = Path().apply {
            val cy = size.height / 2f
            moveTo(size.width * 0.50f, cy)
            lineTo(size.width * 0.96f, cy)
        }
        drawPath(
            path = barPath,
            color = Color(0xFF4285F4),
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
        )
    }
}
