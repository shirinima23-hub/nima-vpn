package com.nima.vpn

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import android.util.Base64
import android.widget.*
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val source = "https://raw.githubusercontent.com/barry-far/V2ray-Config/main/All_Configs_Sub.txt"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 100, 40, 40)
        }
        val status = TextView(this).apply { text = "آماده"; textSize = 20f }
        val button = Button(this).apply { text = "پیدا کردن سرور" }
        box.addView(status)
        box.addView(button)
        setContentView(box)

        button.setOnClickListener {
            button.isEnabled = false
            status.text = "در حال بررسی..."
            // کار اینترنتی باید خارج از رشته اصلی باشد
            thread {
                val result = runCatching { scan() }
                runOnUiThread {
                    button.isEnabled = true
                    val good = result.getOrNull()
                    if (good.isNullOrEmpty()) {
                        status.text = "چیزی پیدا نشد"
                    } else {
                        val clip = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clip.setPrimaryClip(ClipData.newPlainText("configs", good.joinToString("\n")))
                        status.text = "${good.size} سرور کپی شد"
                    }
                }
            }
        }
    }

    private fun scan(): List<String> {
        var text = URL(source).openConnection().apply {
            connectTimeout = 15000
            readTimeout = 15000
        }.getInputStream().bufferedReader().readText()
        if (!text.contains("://")) text = String(Base64.decode(text, Base64.DEFAULT))
        val links = text.lines()
            .filter { it.startsWith("vless://") || it.startsWith("trojan://") }
            .shuffled().take(300)
        val pool = Executors.newFixedThreadPool(30)
        val tests = links.map { link -> Callable { ping(link)?.let { it to link } } }
        val found = pool.invokeAll(tests).mapNotNull { it.get() }
        pool.shutdown()
        return found.sortedBy { it.first }.take(30).map { it.second }
    }

    // فقط باز بودن پورت را می‌سنجد، نه کار کردن واقعی سرور
    private fun ping(link: String): Long? = runCatching {
        val u = URI(link.substringBefore('#'))
        val start = System.currentTimeMillis()
        Socket().use { it.connect(InetSocketAddress(u.host, u.port), 4000) }
        System.currentTimeMillis() - start
    }.getOrNull()
}
