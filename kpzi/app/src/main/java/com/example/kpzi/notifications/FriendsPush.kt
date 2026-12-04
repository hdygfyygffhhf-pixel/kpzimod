package com.example.kpzi.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.security.MessageDigest

class FriendsPush : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val app = FirebaseApp.getInstance()
        val user = FirebaseAuth.getInstance(app).currentUser ?: return
        runBlocking { register(this@FriendsPush, FirebaseFirestore.getInstance(app), user.uid, token) }
    }

    @SuppressLint("MissingPermission")
    override fun onMessageReceived(message: RemoteMessage) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val data = message.data
        if (data["uid"] != uid || !NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        if (data["until"]?.toLongOrNull()?.let { it <= System.currentTimeMillis() } == true) return
        val settings = getSharedPreferences("kpzi_friends_device", MODE_PRIVATE)
        val en = settings.getBoolean("english", false)
        val title = when (data["kind"]) {
            "friend" -> if (en) "New friend request" else "คำขอเป็นเพื่อนใหม่"
            "invite" -> if (en) "Farm invitation" else "คำเชิญเข้าฟาร์ม"
            "request" -> if (en) "Request to join your farm" else "คำขอเข้าฟาร์ม"
            "online" -> if (en) "A friend is online" else "เพื่อนเพิ่งออนไลน์"
            "approval" -> if (en) "Farm request approved" else "เพื่อนอนุญาตให้เข้าฟาร์มแล้ว"
            else -> return
        }
        val id = (data["event"] ?: message.messageId ?: title).hashCode()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, if (en) "Friends and farms" else "เพื่อนและฟาร์ม", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(KpziNotificationHelper.EXTRA_TARGET_TAB, if (data["kind"] == "online") "friends" else "friends_inbox")
        val open = PendingIntent.getActivity(this, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        NotificationManagerCompat.from(this).notify(id, NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(if (data["kind"] == "online") { if (en) "Open your friends list." else "เปิดรายชื่อเพื่อนใน KPZI" }
                else if (en) "Open KPZI to respond." else "เปิด KPZI เพื่อตอบกลับ")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build())
    }

    companion object {
        private const val CHANNEL = "kpzi_friend_alerts"

        internal suspend fun register(context: Context, db: FirebaseFirestore, uid: String, newToken: String? = null): Boolean {
            if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
            return try {
                withTimeoutOrNull(8_000L) {
                    val token = newToken ?: FirebaseMessaging.getInstance().token.await()
                    val hash = MessageDigest.getInstance("SHA-256").digest(token.toByteArray())
                        .joinToString("") { "%02x".format(it) }
                    db.collection("users").document(uid).collection("push_devices").document(hash)
                        .set(mapOf("token" to token, "updatedAt" to FieldValue.serverTimestamp())).await()
                    true
                } ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }

        internal fun setLanguage(context: Context, code: String) {
            context.getSharedPreferences("kpzi_friends_device", Context.MODE_PRIVATE).edit()
                .putBoolean("english", code == "en").apply()
        }
    }
}
