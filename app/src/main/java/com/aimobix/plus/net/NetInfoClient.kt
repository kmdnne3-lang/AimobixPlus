package com.aimobix.plus.net

import com.aimobix.plus.model.NetInfo
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Looks up the device public IP and rough location from the public service
 * ipwho.is (HTTPS). This is the only third-party request the app makes and
 * it is triggered by the user opening/refreshing the home screen.
 */
object NetInfoClient {

    private const val ENDPOINT = "https://ipwho.is/"

    fun fetch(): NetInfo? {
        return try {
            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            conn.inputStream.use { input ->
                val body = input.bufferedReader().readText()
                val json = JSONObject(body)
                if (json.optBoolean("success", false)) {
                    NetInfo(
                        ip = json.optString("ip", null),
                        country = json.optString("country", null),
                        city = json.optString("city", null),
                        flag = json.optJSONObject("flag")?.optString("emoji", null)
                    )
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
