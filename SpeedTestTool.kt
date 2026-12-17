package com.us.testingapp

import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class SpeedTestTool(private val activity: MainActivity) {

    private var tvStatus: TextView? = null
    private var tvResult: TextView? = null
    private var btnStart: Button? = null
    @Volatile private var isTesting: Boolean = false
    @Volatile private var cancelRequested: Boolean = false

    fun buildView(): View {
        val sv = ScrollView(activity)
        sv.setFillViewport(true)
        val box = activity.makeTabContainer()

        val card = activity.makeCard()
        card.addView(activity.makeCardTitle("Internet Speed & Ping Test (Kotlin Module)"))

        val stTv = TextView(activity)
        stTv.setText("Tap Start Test to check Ping, Download & Upload speed")
        stTv.setTextColor(Color.parseColor("#CBD5E1"))
        stTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        tvStatus = stTv
        card.addView(stTv)

        val bStart = activity.makeActionButton("Start Speed Test", "#059669")
        val blp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        blp.topMargin = activity.dp(10)
        bStart.setOnClickListener {
            if (isTesting) {
                cancelRequested = true
                activity.toast("Stopping test...")
            } else {
                runSpeedTest()
            }
        }
        btnStart = bStart
        card.addView(bStart, blp)
        box.addView(card)

        val resCard = activity.makeCard()
        val rlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        rlp.topMargin = activity.dp(10)
        resCard.addView(activity.makeCardTitle("Test Results"))

        val resTv = TextView(activity)
        resTv.setText("Ping: -- ms\nDownload: -- Mbps\nUpload: -- Mbps\nIP Address: --")
        resTv.setTextColor(Color.parseColor("#E2E8F0"))
        resTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        resTv.setLineSpacing(activity.dp(4).toFloat(), 1.0f)
        tvResult = resTv
        resCard.addView(resTv)
        box.addView(resCard, rlp)

        sv.addView(box)
        return sv
    }

    fun cancelTest() {
        cancelRequested = true
    }

    private fun runSpeedTest() {
        isTesting = true
        cancelRequested = false
        btnStart?.let {
            it.setText("Stop Test")
            activity.setRoundedBg(it, "#DC2626", 10)
        }
        updateUi("Step 1/3: Measuring Ping...", "#FACC15", null)

        Thread {
            try {
                var pingSum = 0L
                var pingOk = 0
                var clientIp = "Unavailable"
                var colo = ""
                for (i in 0 until 3) {
                    if (cancelRequested) break
                    val t0 = System.currentTimeMillis()
                    val trace = activity.httpGetText("https://1.1.1.1/cdn-cgi/trace", 8000)
                    pingSum += (System.currentTimeMillis() - t0)
                    pingOk++
                    if (i == 0) {
                        for (ln in trace.split("\n")) {
                            if (ln.startsWith("ip=")) clientIp = ln.substring(3).trim()
                            else if (ln.startsWith("colo=")) colo = ln.substring(5).trim()
                        }
                    }
                }
                if (pingOk == 0) throw Exception("No internet connection")
                val avgPing = Math.max(1L, pingSum / pingOk)
                val ipInfo = if (colo.isEmpty()) clientIp else "$clientIp ($colo)"

                updateUi(
                    "Step 2/3: Testing Download Speed...",
                    "#38BDF8",
                    "Ping: $avgPing ms\nDownload: Testing...\nUpload: Waiting...\nIP Address: $ipInfo"
                )

                var dlMbps = 0.0
                if (!cancelRequested) {
                    val dConn = URL("https://speed.cloudflare.com/__down?bytes=3000000")
                        .openConnection() as HttpURLConnection
                    dConn.setRequestMethod("GET")
                    dConn.setConnectTimeout(10000)
                    dConn.setReadTimeout(20000)
                    val dStart = System.nanoTime()
                    val input = dConn.getInputStream()
                    val buf = ByteArray(16384)
                    var totalBytes = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1 || cancelRequested) break
                        totalBytes += n.toLong()
                    }
                    input.close()
                    dConn.disconnect()
                    val sec = Math.max(0.05, (System.nanoTime() - dStart) / 1e9)
                    dlMbps = (totalBytes.toDouble() * 8.0) / (sec * 1000000.0)
                }

                updateUi(
                    "Step 3/3: Testing Upload Speed...",
                    "#38BDF8",
                    "Ping: $avgPing ms\nDownload: " +
                        String.format(Locale.US, "%.2f Mbps", dlMbps) +
                        "\nUpload: Testing...\nIP Address: $ipInfo"
                )

                var ulMbps = -1.0
                if (!cancelRequested) {
                    try {
                        val payload = ByteArray(512 * 1024)
                        val uConn = URL("https://speed.cloudflare.com/__up")
                            .openConnection() as HttpURLConnection
                        uConn.setRequestMethod("POST")
                        uConn.setDoOutput(true)
                        uConn.setConnectTimeout(10000)
                        uConn.setReadTimeout(20000)
                        uConn.setFixedLengthStreamingMode(payload.size)
                        uConn.setRequestProperty("Content-Type", "application/octet-stream")
                        val uStart = System.nanoTime()
                        val os = uConn.getOutputStream()
                        var offset = 0
                        while (offset < payload.size && !cancelRequested) {
                            val chunk = Math.min(16384, payload.size - offset)
                            os.write(payload, offset, chunk)
                            offset += chunk
                        }
                        os.flush()
                        os.close()
                        uConn.getResponseCode()
                        uConn.disconnect()
                        val uSec = Math.max(0.05, (System.nanoTime() - uStart) / 1e9)
                        ulMbps = (offset.toDouble() * 8.0) / (uSec * 1000000.0)
                    } catch (_: Exception) {
                        ulMbps = -1.0
                    }
                }

                val rating = when {
                    dlMbps >= 25.0 -> "Excellent"
                    dlMbps >= 10.0 -> "Good"
                    dlMbps >= 3.0 -> "Average"
                    else -> "Slow"
                }
                val ulText = if (ulMbps >= 0.0) String.format(Locale.US, "%.2f Mbps", ulMbps) else "N/A"
                val doneRes = "Ping: $avgPing ms\n" +
                    "Download: " + String.format(Locale.US, "%.2f Mbps", dlMbps) + " ($rating)\n" +
                    "Upload: $ulText\n" +
                    "IP Address: $ipInfo"

                activity.getMainHandler().post {
                    isTesting = false
                    btnStart?.let {
                        it.setText("Start Speed Test")
                        activity.setRoundedBg(it, "#059669", 10)
                    }
                    tvStatus?.setText(if (cancelRequested) "Test stopped" else "Speed test completed!")
                    tvStatus?.setTextColor(Color.parseColor(if (cancelRequested) "#FACC15" else "#4ADE80"))
                    if (!cancelRequested) {
                        tvResult?.setText(doneRes)
                    }
                }
            } catch (e: Exception) {
                val errMsg = e.message ?: "Connection failed"
                activity.getMainHandler().post {
                    isTesting = false
                    btnStart?.let {
                        it.setText("Start Speed Test")
                        activity.setRoundedBg(it, "#059669", 10)
                    }
                    tvStatus?.setText("Test failed: $errMsg")
                    tvStatus?.setTextColor(Color.parseColor("#F87171"))
                }
            }
        }.start()
    }

    private fun updateUi(statusText: String, colorHex: String, resultText: String?) {
        activity.getMainHandler().post {
            tvStatus?.setText(statusText)
            tvStatus?.setTextColor(Color.parseColor(colorHex))
            if (resultText != null) {
                tvResult?.setText(resultText)
            }
        }
    }
}
