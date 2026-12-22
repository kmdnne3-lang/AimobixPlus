package com.aimobix.plus.data

import android.content.Context
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.aimobix.plus.model.ImportedConfig
import org.json.JSONArray
import org.json.JSONObject

/**
 * Encrypted storage for user-imported VPN configs.
 * Sensitive payloads (tokens, keys, credentials inside share links) are never
 * written in plain text: the whole list lives in EncryptedSharedPreferences.
 */
class ConfigStore private constructor(context: Context) {

    companion object {
        private val INSTANCE_LOCK = Any()
        private var instance: ConfigStore? = null

        fun get(context: Context): ConfigStore = synchronized(INSTANCE_LOCK) {
            instance ?: ConfigStore(context.applicationContext).also { instance = it }
        }
    }

    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "aimobix_secure_configs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @Synchronized
    fun getAll(): List<ImportedConfig> {
        val raw = prefs.getString("configs", null) ?: return emptyList()
        return try {
            val arr = JSONArray(String(Base64.decode(raw, Base64.NO_WRAP)))
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                ImportedConfig(
                    id = o.getLong("id"),
                    protocol = o.getString("protocol"),
                    server = o.getString("server"),
                    port = o.getInt("port"),
                    remark = o.optString("remark"),
                    raw = o.getString("raw"),
                    createdAt = o.getLong("createdAt")
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun add(config: ImportedConfig) {
        val list = getAll().filterNot { it.id == config.id } + config
        save(list)
    }

    @Synchronized
    fun delete(id: Long) {
        save(getAll().filterNot { it.id == id })
    }

    private fun save(list: List<ImportedConfig>) {
        try {
            val arr = JSONArray()
            list.forEach {
                arr.put(
                    JSONObject()
                        .put("id", it.id)
                        .put("protocol", it.protocol)
                        .put("server", it.server)
                        .put("port", it.port)
                        .put("remark", it.remark)
                        .put("raw", it.raw)
                        .put("createdAt", it.createdAt)
                )
            }
            prefs.edit().putString("configs", Base64.encodeToString(arr.toString().toByteArray(), Base64.NO_WRAP)).apply()
        } catch (_: Exception) {
        }
    }
}
