package com.nexuspyr.musicpro.ui.screen

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Visible official NetEase Cloud Music login sheet using WebView.
 * The user completes official login directly on music.163.com; once MUSIC_U is issued by
 * NetEase, the session cookie is returned to MainActivity for Keystore-encrypted storage.
 */
class NeteaseLoginActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var desktopMode by mutableStateOf(false)
    private var statusHint by mutableStateOf("请在官方页面完成登录，成功后将自动同步")
    private var submitted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (intent.getBooleanExtra(EXTRA_CLEAR_COOKIES, false)) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (!submitted) {
                    delay(1200L)
                    tryCaptureCookie(silent = true)
                }
            }
        }

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { finish() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "关闭")
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "登录网易云音乐",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = statusHint,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = {
                                    desktopMode = !desktopMode
                                    applyModeAndReload()
                                },
                            ) {
                                Icon(
                                    imageVector = if (desktopMode) Icons.Rounded.Smartphone else Icons.Rounded.Computer,
                                    contentDescription = "切换桌面或移动版",
                                )
                            }
                            IconButton(onClick = { webView?.reload() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "刷新")
                            }
                            TextButton(onClick = { tryCaptureCookie(silent = false) }) {
                                Icon(Icons.Rounded.Check, contentDescription = null)
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("完成")
                            }
                        }
                        HorizontalDivider()
                        AndroidView(
                            factory = { ctx -> createWebView(ctx).also { webView = it } },
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(context: Context): WebView {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        return WebView(context).apply {
            cm.setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
            }
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    tryCaptureCookie(silent = true)
                }
            }
            loadUrl(if (desktopMode) DESKTOP_LOGIN_URL else MOBILE_LOGIN_URL)
        }
    }

    private fun applyModeAndReload() {
        val wv = webView ?: return
        wv.settings.userAgentString = if (desktopMode) DESKTOP_UA else MOBILE_UA
        wv.loadUrl(if (desktopMode) DESKTOP_LOGIN_URL else MOBILE_LOGIN_URL)
        statusHint = if (desktopMode) "已切换桌面版（可扫码或手机号登录）" else "已切换移动版（可手机号或验证码登录）"
    }

    private fun tryCaptureCookie(silent: Boolean) {
        if (submitted) return
        val cm = CookieManager.getInstance()
        cm.flush()
        val combined = listOf("https://music.163.com", "https://interface.music.163.com")
            .mapNotNull { cm.getCookie(it) }
            .flatMap { it.split(';') }
            .map { it.trim() }
            .filter { '=' in it }
            .associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }

        val musicU = combined["MUSIC_U"]
        if (!musicU.isNullOrBlank()) {
            submitted = true
            val filtered = combined.filterKeys { it in SESSION_KEYS }
                .entries.joinToString("; ") { "${it.key}=${it.value}" }
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_COOKIE, filtered))
            finish()
        } else if (!silent) {
            statusHint = "尚未检测到登录态，请先完成账号登录"
        }
    }

    override fun onDestroy() {
        webView?.destroy()
        webView = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_CLEAR_COOKIES = "clear_cookies"
        const val EXTRA_COOKIE = "netease_cookie"
        private const val MOBILE_LOGIN_URL = "https://music.163.com/m/login"
        private const val DESKTOP_LOGIN_URL = "https://music.163.com/login"
        private const val MOBILE_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private val SESSION_KEYS = setOf("MUSIC_U", "__csrf", "NMTID")

        fun createIntent(context: Context, clearCookies: Boolean = false): Intent =
            Intent(context, NeteaseLoginActivity::class.java)
                .putExtra(EXTRA_CLEAR_COOKIES, clearCookies)
    }
}
