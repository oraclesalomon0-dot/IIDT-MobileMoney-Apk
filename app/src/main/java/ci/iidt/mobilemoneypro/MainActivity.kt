package ci.iidt.mobilemoneypro

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telephony.SmsManager
import android.webkit.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView

    private val txReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "ci.iidt.mobilemoneypro.NEW_TX") {
                val op = intent.getStringExtra("operator") ?: return
                val type = intent.getStringExtra("type") ?: return
                val amt = intent.getLongExtra("amount", 0L)
                val raw = (intent.getStringExtra("raw") ?: "").replace("'", "\\'").replace("\n", " ")
                webView.post {
                    webView.evaluateJavascript("if(window.onNativeAutoTx)window.onNativeAutoTx('$op','$type',$amt,'$raw');", null)
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("https://wa.me") || url.startsWith("whatsapp://") || url.startsWith("tel:") || url.startsWith("mailto:")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
                    return true
                }
                return false
            }
        }
        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun openNotificationAccess() {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            @JavascriptInterface
            fun dialNumberOrUssd(code: String) {
                val clean = code.trim()
                val uri = Uri.parse("tel:" + Uri.encode(clean))
                try { startActivity(Intent(Intent.ACTION_DIAL, uri)) } catch (_: Exception) {}
            }
            @JavascriptInterface
            fun openWaveApp() {
                val pm = packageManager
                val intent = pm.getLaunchIntentForPackage("com.wave.personal")
                    ?: pm.getLaunchIntentForPackage("com.wave.business")
                if (intent != null) startActivity(intent)
            }
            @JavascriptInterface
            fun sendSilentSms(phone: String, message: String) {
                val dest = phone.replace("[^0-9+]".toRegex(), "")
                if (dest.length < 8) return
                if (ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED) {
                    try {
                        val sm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) getSystemService(SmsManager::class.java)
                        else @Suppress("DEPRECATION") SmsManager.getDefault()
                        val parts = sm.divideMessage(message)
                        sm.sendMultipartTextMessage(dest, null, parts, null, null)
                    } catch (_: Exception) {}
                }
            }
        }, "AndroidBridge")

        val perms = arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS)
        if (perms.any { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }) {
            ActivityCompat.requestPermissions(this, perms, 101)
        }
        val filter = IntentFilter("ci.iidt.mobilemoneypro.NEW_TX")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(txReceiver, filter, RECEIVER_NOT_EXPORTED)
        else registerReceiver(txReceiver, filter)

        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onDestroy() {
        try { unregisterReceiver(txReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }
}
