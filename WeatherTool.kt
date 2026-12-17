package com.us.testingapp

import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

class WeatherTool(private val activity: MainActivity) {

    private var etCity: EditText? = null
    private var tvResult: TextView? = null
    private var isLoading: Boolean = false

    fun buildView(): View {
        val sv = ScrollView(activity)
        sv.setFillViewport(true)
        val box = activity.makeTabContainer()

        val searchCard = activity.makeCard()
        searchCard.addView(activity.makeCardTitle("Check City Weather (Kotlin Module)"))

        val savedCity = activity.getPrefs().getString("last_weather_city", "Lahore") ?: "Lahore"
        val input = activity.makeInput("Enter city name (e.g. Lahore, Faisalabad)")
        input.setText(savedCity)
        etCity = input
        searchCard.addView(input)

        val bCheck = activity.makeActionButton("Check Live Weather", "#0284C7")
        val clp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        clp.topMargin = activity.dp(8)
        bCheck.setOnClickListener {
            val c = etCity?.getText()?.toString()?.trim() ?: ""
            if (c.isEmpty()) {
                activity.toast("Please enter a city name")
            } else {
                fetchLiveWeather(c)
            }
        }
        searchCard.addView(bCheck, clp)

        val quickRow = LinearLayout(activity)
        quickRow.setOrientation(LinearLayout.HORIZONTAL)
        val qlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        qlp.topMargin = activity.dp(8)
        val cities = arrayOf("Lahore", "Karachi", "Islamabad", "Faisalabad")
        for (city in cities) {
            val cb = Button(activity)
            cb.setText(city)
            cb.setAllCaps(false)
            cb.setSingleLine(true)
            cb.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            cb.setTextColor(Color.WHITE)
            cb.setPadding(activity.dp(2), activity.dp(6), activity.dp(2), activity.dp(6))
            activity.setRoundedBg(cb, "#334155", 8)
            val cblp = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f)
            cblp.setMargins(activity.dp(2), 0, activity.dp(2), 0)
            cb.setOnClickListener {
                etCity?.setText(city)
                fetchLiveWeather(city)
            }
            quickRow.addView(cb, cblp)
        }
        searchCard.addView(quickRow, qlp)
        box.addView(searchCard)

        val resCard = activity.makeCard()
        val rlp = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        rlp.topMargin = activity.dp(10)
        resCard.addView(activity.makeCardTitle("Live Mausam Report"))

        val resTv = TextView(activity)
        resTv.setText("Loading weather for $savedCity...")
        resTv.setTextColor(Color.parseColor("#E2E8F0"))
        resTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        resTv.setLineSpacing(activity.dp(4).toFloat(), 1.0f)
        tvResult = resTv
        resCard.addView(resTv)
        box.addView(resCard, rlp)

        sv.addView(box)
        fetchLiveWeather(savedCity)
        return sv
    }

    private fun fetchLiveWeather(cityQuery: String) {
        if (isLoading) return
        isLoading = true
        activity.getPrefs().edit().putString("last_weather_city", cityQuery).apply()
        tvResult?.setText("Fetching live weather for $cityQuery...")
        tvResult?.setTextColor(Color.parseColor("#FACC15"))

        Thread {
            try {
                val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=" +
                    URLEncoder.encode(cityQuery, "UTF-8") + "&count=1&language=en&format=json"
                val geoRaw = activity.httpGetText(geoUrl, 12000)
                val geoObj = JSONObject(geoRaw)
                val results = geoObj.optJSONArray("results")
                if (results == null || results.length() == 0) {
                    throw Exception("City not found: $cityQuery")
                }
                val loc = results.getJSONObject(0)
                val placeName = loc.optString("name", cityQuery)
                val country = loc.optString("country", "")
                val lat = loc.getDouble("latitude")
                val lon = loc.getDouble("longitude")

                val wUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min&timezone=auto"
                val wRaw = activity.httpGetText(wUrl, 12000)
                val wObj = JSONObject(wRaw)
                val cur = wObj.getJSONObject("current")
                val temp = cur.optDouble("temperature_2m", 0.0)
                val feels = cur.optDouble("apparent_temperature", temp)
                val hum = cur.optInt("relative_humidity_2m", 0)
                val wind = cur.optDouble("wind_speed_10m", 0.0)
                val wcode = cur.optInt("weather_code", 0)

                var hiLo = ""
                val daily = wObj.optJSONObject("daily")
                if (daily != null) {
                    val mx = daily.optJSONArray("temperature_2m_max")
                    val mn = daily.optJSONArray("temperature_2m_min")
                    if (mx != null && mn != null && mx.length() > 0 && mn.length() > 0) {
                        hiLo = String.format(
                            Locale.US,
                            "\nToday High / Low: %.1f°C / %.1f°C",
                            mx.optDouble(0),
                            mn.optDouble(0)
                        )
                    }
                }

                val headerPlace = if (country.isEmpty()) placeName else "$placeName, $country"
                val report = headerPlace +
                    "\n\nTemperature: " + String.format(Locale.US, "%.1f°C", temp) +
                    "\nCondition: " + describeWeatherCode(wcode) +
                    "\nFeels Like: " + String.format(Locale.US, "%.1f°C", feels) +
                    "\nHumidity: $hum%" +
                    "\nWind Speed: " + String.format(Locale.US, "%.1f km/h", wind) +
                    hiLo

                activity.getMainHandler().post {
                    isLoading = false
                    tvResult?.setText(report)
                    tvResult?.setTextColor(Color.parseColor("#E2E8F0"))
                }
            } catch (e: Exception) {
                val errMsg = e.message ?: "Network error"
                activity.getMainHandler().post {
                    isLoading = false
                    tvResult?.setText("Weather error: $errMsg")
                    tvResult?.setTextColor(Color.parseColor("#F87171"))
                }
            }
        }.start()
    }

    private fun describeWeatherCode(code: Int): String {
        return when {
            code == 0 -> "Clear Sky (Saaf Mausam)"
            code == 1 || code == 2 -> "Partly Cloudy"
            code == 3 -> "Overcast / Cloudy"
            code == 45 || code == 48 -> "Fog / Mist"
            code in 51..57 -> "Light Drizzle"
            code in 61..67 -> "Rain (Barish)"
            code in 71..77 -> "Snow"
            code in 80..82 -> "Rain Showers"
            code >= 95 -> "Thunderstorm"
            else -> "Normal Weather"
        }
    }
}
