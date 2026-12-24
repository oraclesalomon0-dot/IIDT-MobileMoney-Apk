package ci.iidt.mobilemoneypro

import android.Manifest
import android.annotation.SuppressLint
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var webView: WebView

    private val txReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val op = intent.getStringExtra("operator") ?: return
            val amt = intent.getStringExtra("amount") ?: return
            val raw = (intent.getStringExtra("raw") ?: "").replace("'", "\\'").replace("\n", " ")
            webView.post {
                webView.evaluateJavascript("if(window.onNativeMobileMoneyTx){window.onNativeMobileMoneyTx('$op','$amt','$raw');}", null)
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
        }
        webView.webChromeClient = WebChromeClient()
        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val url = request.url.toString()
                if (url.startsWith("https://wa.me") || url.startsWith("whatsapp://") || url.startsWith("tel:")) {
                    startActivity(Intent(Intent.ACTION_VIEW, request.url))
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
                val encoded = Uri.encode(code)
                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$encoded"))
                startActivity(intent)
            }
        }, "AndroidBridge")

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.READ_SMS), 101)
        }

        val filter = IntentFilter("ci.iidt.mobilemoneypro.NEW_TX")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(txReceiver, filter, RECEIVER_EXPORTED)
        } else {
            registerReceiver(txReceiver, filter)
        }

        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onDestroy() {
        unregisterReceiver(txReceiver)
        super.onDestroy()
    }
}
