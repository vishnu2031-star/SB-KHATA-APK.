package com.sbkhata.app

import android.app.Notification
import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONArray
import org.json.JSONObject

class UpiNotificationService : NotificationListenerService() {

    private val allowedPackages = setOf(
        "in.org.npci.upiapp",
        "com.google.android.apps.nbu.paisa.user",
        "com.phonepe.app",
        "net.one97.paytm",
        "com.whatsapp",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in allowedPackages) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val fullText = "$title $text".trim()
        if (fullText.isBlank()) return

        val amountRegex = Regex("""(?:rs\.?|inr|₹)\s*([0-9,]+(?:\.[0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        val amount = amountRegex.find(fullText)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return
        if (amount <= 0) return

        val isReceived = Regex("""\b(credited|received|deposited|got)\b""", RegexOption.IGNORE_CASE).containsMatchIn(fullText)
        val isPaid = Regex("""\b(debited|paid|sent|transferred)\b""", RegexOption.IGNORE_CASE).containsMatchIn(fullText)
        if (!isReceived && !isPaid) return

        val refRegex = Regex("""(?:utr|ref(?:\s*no\.?)?|txn)\s*[:#-]?\s*([A-Za-z0-9]{6,22})""", RegexOption.IGNORE_CASE)
        val utr = refRegex.find(fullText)?.groupValues?.get(1).orEmpty()

        val entry = JSONObject().apply {
            put("type", if (isReceived) "GOT" else "GAVE")
            put("amount", amount)
            put("utr", utr)
            put("rawText", fullText)
            put("source", sbn.packageName)
            put("date", System.currentTimeMillis())
        }

        val prefs = getSharedPreferences("sb_khata_queue", MODE_PRIVATE)
        val queue = JSONArray(prefs.getString("pending_upi", "[]"))
        queue.put(entry)
        prefs.edit().putString("pending_upi", queue.toString()).apply()

        sendBroadcast(Intent("com.sbkhata.NEW_UPI"))
    }
}

