package com.example.kpzi.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithText
import com.example.kpzi.coop.CoopRoom
import androidx.compose.ui.test.performClick
import com.example.kpzi.data.local.SettingsPreferences
import com.example.kpzi.data.remote.CloudFriendship
import com.example.kpzi.data.remote.FirestoreFriendsRepository
import com.example.kpzi.data.remote.FriendEntry
import com.example.kpzi.data.remote.FriendRequestEntry
import com.example.kpzi.data.remote.FriendPresence
import com.example.kpzi.data.remote.FriendQrCode
import com.example.kpzi.ui.coop.qrBitmap
import com.example.kpzi.ui.coop.LobbyInviteButton
import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import com.example.kpzi.data.remote.FriendStatus
import com.example.kpzi.data.remote.PlayerFriendCard
import com.example.kpzi.data.remote.partitionFriendshipsForUser
import com.example.kpzi.domain.model.NexusModSummary
import com.example.kpzi.ui.i18n.AppLanguage
import com.example.kpzi.ui.i18n.LocalAppLanguage
import com.example.kpzi.ui.screens.FriendsActivity
import com.example.kpzi.ui.screens.FriendsProfile
import com.example.kpzi.ui.screens.FriendsScreen
import com.example.kpzi.ui.screens.InviteFriendsPickerDialog
import com.example.kpzi.ui.screens.PresenceStatus
import com.example.kpzi.ui.screens.SourceFriendEntry
import com.example.kpzi.ui.screens.friendsPalette
import com.example.ui.theme.KpziTheme
import com.example.ui.theme.LocalKpziColors
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h852dp-xxhdpi")
class SocialAndFavoritesTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun signedOutFriendsScreenHasWorkingSignInEntry() {
        var openedAccount = false
        compose.setContent {
            KpziTheme {
                FriendsScreen(
                    profile = null,
                    myPlayerCard = null,
                    friends = emptyList(),
                    incomingRequests = emptyList(),
                    outgoingRequests = emptyList(),
                    openRooms = emptyMap(),
                    isBusy = false,
                    onSendFriendRequest = {},
                    onAcceptRequest = {},
                    onDeclineOrCancelRequest = {},
                    onRemoveFriend = {},
                    onJoinFriendRoom = {},
                    onOpenGoogleAuth = { openedAccount = true },
                    onShowMessage = {},
                )
            }
        }
        compose.onNodeWithTag("friends_login_required_button").assertIsDisplayed().performClick()
        assertTrue(openedAccount)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun sourceFriendsLayoutShowsProfileQrAndKeepsFriendAndRoomActions() {
        val actions = mutableListOf<String>()
        val code = "KPZ7F64A2C9D"
        val room = CoopRoom("123456", "ฟาร์มแสงดาว", 2, 8, "open", true, true, null, "Nok")
        val fullRoom = room.copy(code = "234567", roomName = "ฟาร์มดอกไม้", state = "full", players = 8, farmType = "forest")
        val now = System.currentTimeMillis()
        val playing = FriendPresence(now, now, now - 56 * 60 * 1000L, room.code, 0L)
        val online = FriendPresence(now, now, null, null, 0L)
        val away = FriendPresence(now, now - 8 * 60 * 1000L, null, null, 0L)
        val offline = FriendPresence(now - 25 * 60 * 1000L, now - 25 * 60 * 1000L, null, null, 0L)
        compose.setContent {
            KpziTheme(themeMode = ThemeMode.DARK) {
                Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f)) {
                        FriendsScreen(
                            profile = FriendsProfile("self", "Kpzi", "kpzi@example.com"),
                            myPlayerCard = PlayerFriendCard("self", "Kpzi", null, code),
                            friends = listOf(
                                FriendEntry("nok-id", "nok", "Nok", null, "KPZ111111111", 0),
                                FriendEntry("ton-id", "ton", "Ton", null, "KPZ222222222", 0),
                                FriendEntry("full-id", "full", "Jane", null, "KPZ333333333", 0),
                                FriendEntry("away-id", "away", "Mali", null, "KPZ444444444", 0),
                                FriendEntry("offline-id", "offline", "Tara", null, "KPZ555555555", 0),
                            ),
                            incomingRequests = listOf(FriendRequestEntry("in", "mali", "Mali", null, "", true, 0)),
                            outgoingRequests = listOf(FriendRequestEntry("out", "tara", "Tara", null, "", false, 0)),
                            openRooms = mapOf("nok" to room, "full" to fullRoom),
                            activity = FriendsActivity(presences = mapOf("nok" to playing, "ton" to online, "away" to away, "offline" to offline)),
                            isBusy = false,
                            onSendFriendRequest = { actions += "send:$it" },
                            onAcceptRequest = { actions += "accept:$it" },
                            onDeclineOrCancelRequest = { actions += "decline:$it" },
                            onRemoveFriend = { actions += "remove:$it" },
                            onJoinFriendRoom = { actions += "join:${it.code}" },
                            onOpenGoogleAuth = {},
                            onShowMessage = { actions += it },
                        )
                    }
                    val colors = LocalKpziColors.current
                    IosBottomTabBar(mainTabs, null, false, KpziRoutes.FRIENDS, colors.border, colors.mutedText) {}
                }
            }
        }
        compose.onNodeWithTag("friends_account_card").assertIsDisplayed()
        compose.onNodeWithTag("account_qr_button").assertIsDisplayed()
        compose.onNodeWithText("kpzi@example.com").assertIsDisplayed()
        compose.onNodeWithText(code).assertIsDisplayed()
        compose.onNodeWithText("KPZ111111111").assertDoesNotExist()
        compose.onNodeWithTag("tab_friends").assertIsSelected()
        compose.onNodeWithTag("friend_join_disabled_full", useUnmergedTree = true).assertHasNoClickAction()
        compose.onNodeWithTag("friend_row_nok").assertIsDisplayed()
        saveFriendsScreenshot()
        compose.onNodeWithTag("friends_header_add_button").assertIsDisplayed()
        compose.onNodeWithTag("add_friend_input").assertDoesNotExist()

        compose.onNodeWithTag("tab_requests").performClick().assertIsSelected()
        compose.onNodeWithTag("friend_row_nok").assertDoesNotExist()
        compose.onNodeWithTag("friends_accept_in").performClick()
        compose.onNodeWithTag("friends_decline_in").performClick()
        compose.onNodeWithTag("friends_cancel_out").assertIsDisplayed()

        compose.onNodeWithTag("tab_rooms").performClick().assertIsSelected()
        compose.onNodeWithTag("friends_accept_in").assertDoesNotExist()
        compose.onNodeWithTag("friend_join_nok").performClick()
        compose.onNodeWithTag("tab_friends").performClick().assertIsSelected()
        assertEquals(listOf("accept:in", "decline:in", "join:123456"), actions)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun friendQrRoundTripAndLegacyCodesNeverTrustAnExternalUrlOrUid() {
        val code = "KPZ7F64A2C9D"
        val payload = FriendQrCode.create(code)
        assertEquals("kpzi://friend?code=$code", payload)
        assertEquals(code, FriendQrCode.parse("kpzi://friend?uid=unverified&code=$code"))
        assertEquals(code, FriendQrCode.parse(" kpz-7f64a2c9d "))
        assertEquals(null, FriendQrCode.parse("kpzi://friend?uid=unverified"))
        assertEquals(null, FriendQrCode.parse("https://friend?code=$code"))
        assertEquals(null, FriendQrCode.parse("kpzi://friend/path?code=$code"))
        assertEquals(null, FriendQrCode.parse("kpzi://friend?code=$code&code=KPZ111111111"))
        val bitmap = qrBitmap(payload, 320, quietZone = 4)
        val pixels = IntArray(320 * 320)
        bitmap.getPixels(pixels, 0, 320, 0, 0, 320, 320)
        val decoded = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(320, 320, pixels)))).text
        assertEquals(code, FriendQrCode.parse(decoded))
        bitmap.recycle()
    }

    @Test fun heartbeatDistinguishesActivityFromGameAndDetectsDisconnect() {
        val lastSeen = 1_000_000L
        val latest = FriendPresence(lastSeen, lastSeen, null, null, 0)
        assertEquals(FriendStatus.ONLINE, latest.status(lastSeen + 4_000))
        assertEquals(FriendStatus.AWAY, latest.copy(lastActiveMs = lastSeen - 320_000).status(lastSeen))
        assertEquals(FriendStatus.PLAYING, latest.copy(playingSinceMs = lastSeen - 600_000).status(lastSeen))
        assertEquals(FriendStatus.OFFLINE, latest.copy(playingSinceMs = lastSeen - 600_000).status(lastSeen + 160_000))
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun lightThemeEnglishFriendsCanOpenSearch() {
        compose.setContent {
            KpziTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    FriendsScreen(
                        profile = FriendsProfile("self", "Kpzi", "kpzi@example.com"),
                        myPlayerCard = PlayerFriendCard("self", "Kpzi", null, "KPZ111111111"),
                        friends = listOf(FriendEntry("peer-id", "peer", "Nok", null, "KPZ222222222", 0)),
                        incomingRequests = emptyList(), outgoingRequests = emptyList(), openRooms = emptyMap(),
                        isBusy = false, onSendFriendRequest = {}, onAcceptRequest = {}, onDeclineOrCancelRequest = {},
                        onRemoveFriend = {}, onJoinFriendRoom = {}, onOpenGoogleAuth = {}, onShowMessage = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Friends").assertIsDisplayed()
        compose.onNodeWithTag("friends_header_add_button").assertIsDisplayed()
        compose.onNodeWithTag("friends_search_toggle").performClick()
        compose.onNodeWithText("Search friend, code, or farm...").assertIsDisplayed()
        compose.onNodeWithText("KPZ111111111").assertIsDisplayed()
        saveFriendsScreenshot("friends-light-en.png")
    }

    @Test fun lobbyInviteIsHostOnlyAndHonorsRoomCapacity() {
        var opened = 0
        compose.setContent {
            KpziTheme {
                Column {
                    Box(Modifier.testTag("guest_lobby")) {
                        LobbyInviteButton(isHost = false, enabled = true, onInvite = { opened++ })
                    }
                    Box(Modifier.testTag("full_lobby")) {
                        LobbyInviteButton(isHost = true, enabled = false, onInvite = { opened++ })
                    }
                    Box(Modifier.testTag("host_lobby")) {
                        LobbyInviteButton(isHost = true, enabled = true, onInvite = { opened++ })
                    }
                }
            }
        }
        compose.onNode(hasTestTag("coop_lobby_invite_friends") and hasAnyAncestor(hasTestTag("guest_lobby"))).assertDoesNotExist()
        compose.onNode(hasTestTag("coop_lobby_invite_friends") and hasAnyAncestor(hasTestTag("full_lobby"))).assertIsNotEnabled()
        compose.onNode(hasTestTag("coop_lobby_invite_friends") and hasAnyAncestor(hasTestTag("host_lobby"))).performClick()
        assertEquals(1, opened)
    }

    @Test fun lobbyPickerShowsThatTheInviteHasBeenSent() {
        val selected = mutableStateOf<String?>(null)
        val room = CoopRoom("123456", "Star Farm", 1, 8, "open", false, false, null, "Host")
        val friend = SourceFriendEntry(
            friend = FriendEntry("friend-id", "friend", "Nok", null, "KPZ111111111", 0),
            room = null,
            presenceStatus = PresenceStatus.ONLINE,
            gameSessionStartedAtMs = null,
            lastSeenAtMs = null,
            notifyWhenOnline = false,
            muted = false,
            roomUnavailable = false,
        )
        compose.setContent {
            KpziTheme(themeMode = ThemeMode.DARK) {
                CompositionLocalProvider(LocalAppLanguage provides AppLanguage.ENGLISH) {
                    InviteFriendsPickerDialog(
                        friends = listOf(friend),
                        activeHostRoom = room,
                        allowOfflineInvites = false,
                        palette = friendsPalette(isDark = true),
                        isBusy = false,
                        onInviteFriend = { selected.value = it.friendUid },
                        onOpenMultiplayerToHost = {},
                        onDismiss = {},
                        sentUids = setOfNotNull(selected.value),
                    )
                }
            }
        }
        compose.onNodeWithText("Star Farm").assertIsDisplayed()
        compose.onNodeWithText("Nok").assertIsDisplayed()
        compose.onNodeWithText("Invite").performClick()
        compose.onNodeWithText("Sent").assertIsNotEnabled()
        assertEquals("friend", selected.value)
    }

    private fun saveFriendsScreenshot(fileName: String = "friends-dark.png") {
        val directory = System.getenv("KPZI_FRIENDS_SHOTS")?.let(::File) ?: return
        directory.mkdirs()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            File(directory, fileName).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
    }

    @Test fun favoriteModSurvivesNewSettingsInstanceAndCanBeRemoved() = runBlocking {
        val context = compose.activity.applicationContext
        val settings = SettingsPreferences(context)
        val mod = NexusModSummary(424242, "Test mod", "Summary", "Author", "1.0", "Game", null, 20, 3, 10)
        assertFalse(settings.favoriteMods.first().any { it.modId == mod.modId })
        settings.toggleFavoriteMod(mod)
        assertTrue(SettingsPreferences(context).favoriteMods.first().contains(mod))
        settings.toggleFavoriteMod(mod)
        assertFalse(SettingsPreferences(context).favoriteMods.first().any { it.modId == mod.modId })
    }

    @Test fun friendCodeAndRequestDirectionMatchTheSignedInUser() {
        val ownCode = FirestoreFriendsRepository.friendCodeForUid("myUid")
        assertTrue(ownCode.matches(Regex("^KPZ[A-F0-9]{9}$")))
        assertEquals(ownCode, FirestoreFriendsRepository.normalizeFriendCodeInput("  ${ownCode.lowercase()}  "))
        val outgoing = CloudFriendship(id = "out", requesterId = "myUid", recipientId = "peer", status = "PENDING")
        val incoming = CloudFriendship(id = "in", requesterId = "anotherPeer", recipientId = "myUid", status = "PENDING")
        val unrelated = CloudFriendship(id = "unrelated", requesterId = "somebody", recipientId = "somebodyElse", status = "ACCEPTED")
        val result = partitionFriendshipsForUser(listOf(outgoing, incoming, unrelated), "myUid")
        assertTrue(result.first.isEmpty())
        assertEquals("anotherPeer", result.second.single().otherUid)
        assertEquals("peer", result.third.single().otherUid)
    }
}
