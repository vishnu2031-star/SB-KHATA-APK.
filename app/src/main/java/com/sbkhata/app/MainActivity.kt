package com.sbkhata.app

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val appUrl = "https://vishnu2031-star.github.io/SB-KHATA/"

    private val upiReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            flushPendingUpiToWeb()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (!isNotificationAccessEnabled()) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    flushPendingUpiToWeb()
                }
            }
            loadUrl(appUrl)
        }
        setContentView(webView)
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter("com.sbkhata.NEW_UPI")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(upiReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(upiReceiver, filter)
        }
        flushPendingUpiToWeb()
    }

    override fun onPause() {
        super.onPause()
        unregisterReceiver(upiReceiver)
    }

    private fun flushPendingUpiToWeb() {
        val prefs = getSharedPreferences("sb_khata_queue", MODE_PRIVATE)
        val raw = prefs.getString("pending_upi", "[]") ?: "[]"
        val arr = JSONArray(raw)
        if (arr.length() == 0) return

        val js = "window.receiveNativeUpiBatch && window.receiveNativeUpiBatch($raw);"
        webView.post {
            webView.evaluateJavascript(js) {
                prefs.edit().putString("pending_upi", "[]").apply()
            }
        }
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return enabled?.contains(packageName) == true
    }
}
