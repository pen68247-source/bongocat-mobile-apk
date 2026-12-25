package com.bongocat.mobile

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.lang.ref.WeakReference

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val fileChooserLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        if (result.resultCode == Activity.RESULT_OK) {
            val data = result.data
            val uris = when {
                data?.data != null -> arrayOf(data.data!!)
                data?.clipData != null -> {
                    val clip = data.clipData!!
                    Array(clip.itemCount) { i -> clip.getItemAt(i).uri }
                }
                else -> null
            }
            callback.onReceiveValue(uris)
        } else {
            callback.onReceiveValue(null)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this).apply {
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        setContentView(webView)
        instanceRef = WeakReference(this)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            databaseEnabled = true
        }
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                view: WebView?,
                callback: ValueCallback<Array<Uri>>?,
                params: FileChooserParams?
            ): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                fileChooserLauncher.launch(Intent.createChooser(intent, "Escolher foto de fundo"))
                return true
            }
        }
        webView.addJavascriptInterface(AndroidBridge(this), "AndroidBridge")
        webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instanceRef?.get() === this) instanceRef = null
    }

    class AndroidBridge(private val ctx: Context) {

        @JavascriptInterface
        fun copyText(text: String) {
            val cb = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cb.setPrimaryClip(ClipData.newPlainText("BongoCat Overlay URL", text))
        }

        @JavascriptInterface
        fun openAccessibilitySettings() {
            val i = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
        }

        @JavascriptInterface
        fun isAccessibilityEnabled(): Boolean {
            val enabledServices = Settings.Secure.getString(
                ctx.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabledServices.contains(ctx.packageName, ignoreCase = true)
        }

        @JavascriptInterface
        fun canDrawOverlays(): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(ctx)
            } else {
                true
            }
        }

        @JavascriptInterface
        fun requestOverlayPermission() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val i = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${ctx.packageName}")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                ctx.startActivity(i)
            }
        }

        @JavascriptInterface
        fun syncState(roomCode: String, mode: String) {
            val prefs = ctx.getSharedPreferences("bongo_prefs", Context.MODE_PRIVATE)
            prefs.edit()
                .putString("room_code", roomCode.trim().uppercase())
                .putString("overlay_mode", mode)
                .apply()
        }

        @JavascriptInterface
        fun setScreenOverlayEnabled(enabled: Boolean) {
            if (enabled) {
                if (canDrawOverlays()) {
                    BongoOverlayService.start(ctx)
                } else {
                    requestOverlayPermission()
                }
            } else {
                BongoOverlayService.stop(ctx)
            }
        }

        @JavascriptInterface
        fun isScreenOverlayRunning(): Boolean {
            return BongoOverlayService.isRunning()
        }

        @JavascriptInterface
        fun openBongoConfigurator() {
            val i = Intent(ctx, BongoEditorActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            ctx.startActivity(i)
        }
    }

    companion object {
        private var instanceRef: WeakReference<MainActivity>? = null

        fun dispatchKeyEvent(action: String, key: String) {
            val activity = instanceRef?.get() ?: return
            activity.runOnUiThread {
                activity.webView.evaluateJavascript(
                    "window.onNativeKeyEvent && window.onNativeKeyEvent('$action','$key');",
                    null
                )
            }
        }
    }
}
