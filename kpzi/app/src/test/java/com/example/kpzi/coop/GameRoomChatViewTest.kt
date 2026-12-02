package com.example.kpzi.coop

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ScrollView
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.text.DateFormat
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w800dp-h480dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GameRoomChatViewTest {
    @Test fun roomBubblesKeepOrderAndShowSenderAndTime() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            val chat = GameRoomChatView(controller.get(), "100123", 1, {}, {})
            controller.get().setContentView(chat)
            val now = 1_764_654_200_000
            val received = CoopChatMessage(2, 2, "พิม", "มาช่วยเก็บผักที่ฟาร์มหน่อย", now)
            val sent = CoopChatMessage(3, 1, "คุณ", "ได้เลย เดี๋ยวเอาเมล็ดไปด้วย 🌱", now)
            chat.addMessages(listOf(sent, received, sent))
            val scroll = descendants(chat).filterIsInstance<ScrollView>().single()
            val rows = scroll.getChildAt(0) as ViewGroup
            assertEquals(2, rows.childCount)
            val left = rows.getChildAt(0) as ViewGroup
            val right = rows.getChildAt(1) as ViewGroup
            assertEquals(Gravity.LEFT, (left.getChildAt(0).layoutParams as FrameLayout.LayoutParams).gravity)
            assertEquals(Gravity.RIGHT, (right.getChildAt(0).layoutParams as FrameLayout.LayoutParams).gravity)
            val text = descendants(left).filterIsInstance<TextView>().map { it.text.toString() }
            assertTrue("พิม" in text)
            assertTrue(received.text in text)
            assertTrue(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(now)) in text)
            chat.addMessages(listOf(CoopChatMessage(1, 2, "พิม", "สวัสดีทุกคน", now), received))
            assertEquals(3, rows.childCount)
            assertTrue(descendants(rows.getChildAt(0)).filterIsInstance<TextView>().any { it.text == "สวัสดีทุกคน" })
            layout(chat, 620, 360)
            System.getenv("KPZI_CHAT_QA")?.let { path ->
                val bitmap = Bitmap.createBitmap(chat.width, chat.height, Bitmap.Config.ARGB_8888)
                chat.draw(Canvas(bitmap))
                File(path).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
    }

    @Test fun composerRemainsUsableInShortLandscapeAndTracksAvailability() {
        Robolectric.buildActivity(Activity::class.java).setup().use { controller ->
            var sends = 0
            val chat = GameRoomChatView(controller.get(), "100123", 1, {}, { sends++ })
            controller.get().setContentView(chat)
            val editor = descendants(chat).filterIsInstance<EditText>().single()
            val button = descendants(chat).first { it.contentDescription == "ส่งข้อความ" }
            assertFalse(button.isEnabled)
            editor.setText("  \n  ")
            assertFalse(button.isEnabled)
            editor.setText("มาเลย")
            assertTrue(button.isEnabled)
            assertTrue(button.performClick())
            assertEquals(1, sends)
            chat.setSending(true)
            assertFalse(button.isEnabled)
            chat.setSending(false)
            assertTrue(button.isEnabled)
            layout(chat, 520, 190)
            assertTrue((editor.parent as View).bottom <= chat.height)
            assertTrue(button.height > 0)
            chat.setAvailable(false)
            assertFalse(editor.isEnabled)
            assertFalse(button.isEnabled)
        }
    }

    private fun descendants(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(descendants(view.getChildAt(i)))
    }

    private fun layout(view: View, width: Int, height: Int) {
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, width, height)
    }
}
