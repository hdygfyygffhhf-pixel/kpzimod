package com.example.kpzi.coop

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Switch
import com.example.R
import com.example.kpzi.ui.i18n.AppLanguage
import java.io.File
import java.util.concurrent.TimeUnit
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "th")
class GameCommsOverlayTest {
    private val now = 600_000L
    private val pid = Process.myPid()

    private fun state(phase: String = "hosting:Connected", age: Long = 1_200, gamePid: Int = pid) = JSONObject()
        .put("code", "100123").put("state", phase).put("players", 2).put("gamePid", gamePid).put("updatedAt", now - age)

    private fun ticket(chat: Boolean = true, voice: Boolean = false, code: String = "100123") = JSONObject()
        .put("code", code).put("token", "a".repeat(32)).put("memberId", 2).put("createdAt", now - 40_000)
        .put("chatEnabled", chat).put("voiceEnabled", voice)

    @Test fun currentFarmExposesOnlyEnabledControls() {
        val chatOnly = GameCommsSession.decode(state(), ticket(), pid, now)!!
        assertTrue(chatOnly.chat)
        assertFalse(chatOnly.voice)
        val voiceOnly = GameCommsSession.decode(state("joined_farm"), ticket(false, true), pid, now)!!
        assertFalse(voiceOnly.chat)
        assertTrue(voiceOnly.voice)
        assertEquals(2, voiceOnly.memberId)
        assertEquals(AppLanguage.ENGLISH, GameCommsSession.decode(state(), ticket().put("uiLanguage", "en"), pid, now)?.language)
        val rosterOnly = GameCommsSession.decode(state(), ticket(false, false), pid, now)!!
        assertFalse(rosterOnly.voice)
        assertFalse(rosterOnly.chat)
    }

    @Test fun oldForegroundAndUnrelatedRoomsDoNotShowControls() {
        assertNull(GameCommsSession.decode(state(gamePid = pid + 1), ticket(), pid, now))
        assertNull(GameCommsSession.decode(state(age = 35_000), ticket(), pid, now))
        assertNull(GameCommsSession.decode(state("stopped:returned_to_title"), ticket(), pid, now))
        assertNull(GameCommsSession.decode(state(), ticket(code = "100124"), pid, now))
    }

    @Test fun smapiCanCallTheAndroidOverlayThroughJavaReflection() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val game = controller.get()
            val lobby = File(game.getExternalFilesDir(null) ?: game.filesDir, "kpzi-coop").apply { mkdirs() }
            val stamp = System.currentTimeMillis()
            File(lobby, "status.json").writeText(state(gamePid = Process.myPid()).put("updatedAt", stamp).toString())
            File(lobby, "session.used.json").writeText(
                ticket().put("createdAt", stamp - 1_000).put("uiLanguage", "en").toString(),
            )
            val bridge = Class.forName("com.example.kpzi.coop.GameCommsOverlay", true, game.classLoader)
            try {
                bridge.getMethod("attach", Activity::class.java).invoke(null, game)
                val content = game.findViewById<ViewGroup>(android.R.id.content)
                fun currentRoot() = content.getChildAt(content.childCount - 1) as ViewGroup
                val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4)
                do {
                    shadowOf(Looper.getMainLooper()).idle()
                    if (currentRoot().visibility == View.VISIBLE) break
                    Thread.sleep(10)
                } while (System.nanoTime() < deadline)
                val root = currentRoot()
                assertEquals(View.VISIBLE, root.visibility)
                val toolbar = root.getChildAt(0) as ViewGroup
                val panel = root.getChildAt(1) as ViewGroup
                val button = toolbar.getChildAt(2)
                assertEquals(4, root.childCount)
                assertEquals(View.GONE, panel.visibility)
                assertTrue(button.isClickable)
                button.performClick()
                assertEquals(View.VISIBLE, panel.visibility)
                val controls = panel.getChildAt(1) as ViewGroup
                assertEquals(View.GONE, controls.getChildAt(0).visibility)
                assertEquals(View.GONE, controls.getChildAt(2).visibility)
                assertEquals("Open in-game chat", controls.getChildAt(1).contentDescription)
                button.performClick()
                assertFalse((root as GameCommsDock).expanded)
                bridge.getMethod("pause", Activity::class.java).invoke(null, game)
                assertEquals(View.GONE, root.visibility)
                listOf("micAllowed", "micDenied").forEach { method -> bridge.getMethod(method, Activity::class.java).invoke(null, game) }
            } finally {
                bridge.getMethod("detach", Activity::class.java).invoke(null, game)
                lobby.deleteRecursively()
            }
        }
    }

    @Test fun dockStaysBesideToolbarAndOutsideTouchPassesToGame() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val game = controller.get()
            val toolbar = View(game).apply {
                minimumWidth = game.dp(144)
                isClickable = true
                background = game.voiceSurface(VoiceCream, 11, VoiceLine)
            }
            val panel = View(game).apply { minimumHeight = game.dp(800) }
            lateinit var dock: GameCommsDock
            dock = GameCommsDock(game, toolbar, panel) { dock.expand(false, animate = false) }
            game.setContentView(dock)
            dock.expand(true, animate = false)
            val width = game.dp(360)
            val height = game.dp(230)
            dock.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            dock.layout(0, 0, width, height)
            assertEquals(game.dp(60), toolbar.left)
            assertEquals(toolbar.left, panel.left)
            assertTrue(panel.top >= toolbar.bottom)
            assertTrue(panel.right <= width && panel.bottom < height)
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            dock.draw(Canvas(bitmap))
            bitmap.recycle()
            val time = SystemClock.uptimeMillis()
            fun dispatch(action: Int, x: Float, y: Float) = MotionEvent.obtain(time, time, action, x, y, 0).let {
                try { dock.dispatchTouchEvent(it) } finally { it.recycle() }
            }
            assertTrue(dispatch(MotionEvent.ACTION_DOWN, panel.left + 2f, panel.top + 2f))
            dispatch(MotionEvent.ACTION_UP, panel.left + 2f, panel.top + 2f)
            assertTrue(dock.expanded)
            assertFalse(dispatch(MotionEvent.ACTION_DOWN, 1f, 1f))
            assertFalse(dock.expanded)
            assertEquals(View.GONE, panel.visibility)
            assertTrue(dispatch(MotionEvent.ACTION_DOWN, toolbar.left + 2f, toolbar.top + 2f))
            dispatch(MotionEvent.ACTION_MOVE, width.toFloat(), height.toFloat())
            assertEquals(game.dp(60), toolbar.left)
        }
    }

    @Test fun rosterReportsRealMicrophoneStatesAndRestrictsModerationControls() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val game = controller.get()
            var chosenAction: Pair<Int, String>? = null
            val roster = GameRoomRoster(game, { 100 }, { _, _ -> }) { player, action -> chosenAction = player to action }
            val host = CoopPlayer(1, "โฮสต์ทดสอบ", true, true, true, true, inVoice = true, micOn = true)
            val guest = CoopPlayer(2, "เพื่อนทดสอบ", false, true, true, true, inVoice = true, micOn = true, speaking = true)
            val offline = CoopPlayer(3, "ออฟไลน์", false, true, false, false)
            val players = listOf(host, guest, offline)
            fun views(view: View): List<View> = listOf(view) +
                if (view is ViewGroup) (0 until view.childCount).flatMap { views(view.getChildAt(it)) } else emptyList()
            fun labels() = views(roster).filterIsInstance<TextView>().filter { it.isShown }
            fun click(description: String) = labels().single { it.contentDescription == description }.performClick()
            game.setContentView(roster)
            roster.render(players, localId = 1, voiceEnabled = true, unavailable = false)
            assertTrue(labels().any { it.text == "ผู้เล่นออนไลน์ (2)" })
            assertTrue(labels().any { it.text == "เปิดไมค์ 2 · ปิดไมค์ 0" })
            assertTrue(labels().any { it.text == "ออนไลน์ · กำลังพูด" })
            assertTrue(click("จัดการ เพื่อนทดสอบ"))
            val forceMute = labels().single { it.contentDescription == "บังคับปิดไมค์" } as Switch
            assertTrue(forceMute.performClick())
            assertEquals(2 to "mute", chosenAction)
            assertFalse(forceMute.isChecked)
            roster.render(listOf(host, guest.copy(serverMuted = true), offline), localId = 1, voiceEnabled = true, unavailable = false)
            assertTrue(forceMute.isChecked)
            roster.resetMenu()
            roster.render(players, localId = 2, voiceEnabled = true, unavailable = false)
            assertTrue(click("จัดการ โฮสต์ทดสอบ"))
            assertTrue(labels().any { it.text == "ปิดเสียงเฉพาะเครื่องนี้" })
            assertFalse(labels().any { it.text == "บังคับปิดไมค์" || it.text == "เตะออกจากห้อง" })
        }
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "th-w640dp-h360dp-xhdpi")
    @Test fun redesignedHudKeepsItsRosterNarrowAndItsButtonsAligned() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val game = controller.get()
            val roster = GameRoomRoster(game, { 100 }, { _, _ -> }, { _, _ -> })
            var micTaps = 0
            var chatTaps = 0
            var exitTaps = 0
            val hud = GameVoiceHud(game, roster, {}, { micTaps++ }, {}, { chatTaps++ }, { exitTaps++ })
            val root = hud.root
            val backdrop = FrameLayout(game).apply {
                setBackgroundResource(R.drawable.lobby_banner)
                addView(root, FrameLayout.LayoutParams(-1, -1))
            }
            game.setContentView(backdrop)
            root.visibility = View.VISIBLE
            root.expand(true, animate = false)
            val ticket = GameCommsSession("782461", "a".repeat(32), 1, chat = true, voice = true)
            val host = CoopPlayer(1, "ข้าวหอม", true, true, true, true, inVoice = true, latencyMs = 37)
            val guest = CoopPlayer(2, "ใบชา", false, true, true, true, inVoice = true, micOn = true, speaking = true, latencyMs = 121)
            val third = CoopPlayer(3, "ฝน", false, true, true, true, latencyMs = null)
            fun renderGuest(speaking: Boolean) {
                hud.render(ticket, listOf(host, guest.copy(speaking = speaking), third),
                    localMic = false, inVoice = true, voiceReady = true, rosterUnavailable = false)
            }
            renderGuest(false)
            val width = game.dp(640)
            val height = game.dp(360)
            backdrop.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            backdrop.layout(0, 0, width, height)
            val toolbar = root.getChildAt(0) as ViewGroup
            val panel = root.getChildAt(1) as ViewGroup
            val footer = panel.getChildAt(1) as ViewGroup
            assertTrue(toolbar.width <= game.dp(140))
            assertEquals(game.dp(284), panel.width)
            val puppy = requireNotNull(root.findViewWithTag<VoiceCorgi>("voice-corgi"))
            assertEquals(game.dp(94), puppy.width)
            assertTrue(puppy.isShown)
            assertTrue(puppy.top < panel.top)
            assertFalse(puppy.isClickable)
            assertEquals(footer.getChildAt(0).height, footer.getChildAt(1).height)
            assertEquals(footer.getChildAt(1).height, footer.getChildAt(2).height)
            assertTrue(toolbar.getChildAt(1).performClick())
            assertTrue(footer.getChildAt(1).performClick())
            assertTrue(footer.getChildAt(2).performClick())
            assertEquals(1, micTaps)
            assertEquals(1, chatTaps)
            assertEquals(1, exitTaps)
            fun screenshot(name: String) {
                val folder = System.getenv("KPZI_VOICE_SHOTS") ?: return
                val bitmap = Bitmap.createBitmap(backdrop.width, backdrop.height, Bitmap.Config.ARGB_8888)
                backdrop.draw(Canvas(bitmap))
                File(folder).mkdirs()
                File(folder, name).outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
            screenshot("game-voice-hud.png")
            fun findAction(view: View, label: String): View? {
                if (view.contentDescription == label) return view
                if (view is ViewGroup) {
                    for (index in 0 until view.childCount) findAction(view.getChildAt(index), label)?.let { return it }
                }
                return null
            }
            val lastRow = requireNotNull(findAction(roster, "จัดการ ฝน")).parent as View
            val visible = Rect()
            assertTrue(lastRow.getGlobalVisibleRect(visible))
            assertEquals(lastRow.height, visible.height())
            val firstFrame = Bitmap.createBitmap(puppy.width, puppy.height, Bitmap.Config.ARGB_8888)
            val secondFrame = Bitmap.createBitmap(puppy.width, puppy.height, Bitmap.Config.ARGB_8888)
            try {
                puppy.draw(Canvas(firstFrame))
                renderGuest(true)
                puppy.draw(Canvas(secondFrame))
                assertFalse(firstFrame.sameAs(secondFrame))
                firstFrame.eraseColor(0)
                shadowOf(Looper.getMainLooper()).idleFor(230, TimeUnit.MILLISECONDS)
                puppy.draw(Canvas(firstFrame))
                assertFalse(firstFrame.sameAs(secondFrame))
            } finally {
                firstFrame.recycle()
                secondFrame.recycle()
            }
            assertTrue(requireNotNull(findAction(roster, "จัดการ ใบชา")).performClick())
            backdrop.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            backdrop.layout(0, 0, width, height)
            assertTrue(roster.sideMenu.isShown)
            assertTrue(roster.sideMenu.left >= panel.right && roster.sideMenu.right < width)
            assertTrue(roster.sideMenu.bottom < height)
            screenshot("game-voice-player-controls.png")
            val narrowWidth = game.dp(320)
            backdrop.measure(View.MeasureSpec.makeMeasureSpec(narrowWidth, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            backdrop.layout(0, 0, narrowWidth, height)
            assertFalse(roster.sideMenu.isShown)
            assertFalse(footer.isShown)
            assertNotNull(roster.findViewWithTag<View>("voice-local-volume"))
            assertTrue(panel.right < narrowWidth)
            screenshot("game-voice-narrow.png")
            root.expand(false, animate = false)
            assertFalse(puppy.isShown)
        }
    }

    @Test fun gameProcessCanQueryTheExistingVoiceService() {
        val controller = Robolectric.buildService(CoopVoiceService::class.java).create()
        try {
            val service = controller.get()
            val server = Messenger(service.onBind(Intent()))
            var response: Message? = null
            server.send(Message.obtain(null, CoopVoiceService.QueryVoice).apply {
                replyTo = Messenger(Handler(Looper.getMainLooper()) { answer ->
                    response = Message.obtain(answer)
                    true
                })
            })
            shadowOf(Looper.getMainLooper()).idle()
            assertNotNull(response)
            assertEquals(CoopVoiceService.QueryVoice, response!!.what)
            assertFalse(response!!.data.getBoolean(CoopVoiceService.UseMic))
        } finally { controller.destroy() }
    }
}
