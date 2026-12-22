package com.aimobix.plus.net

import android.util.Base64
import com.aimobix.plus.model.ImportedConfig
import org.json.JSONObject
import java.net.URI

/**
 * Real parser for the standard share-link formats of common protocols:
 * vless://, vmess://, trojan://, ss:// and WireGuard plain-text configs.
 * No external SDK is bundled for tunneling, but configs are parsed and kept
 * (encrypted) so the user can manage or hand them to official clients.
 */
object ConfigParser {

    fun parse(raw: String): ImportedConfig? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        return when {
            text.startsWith("vless://") -> parseGeneric(text, "VLESS", 443)
            text.startsWith("trojan://") -> parseGeneric(text, "TROJAN", 443)
            text.startsWith("ss://") -> parseSs(text)
            text.startsWith("vmess://") -> parseVmess(text)
            text.contains("[Interface]") && text.contains("Endpoint") -> parseWireGuard(text)
            else -> null
        }
    }

    private fun parseGeneric(text: String, protocol: String, defaultPort: Int): ImportedConfig? {
        return try {
            val uri = URI(text)
            val host = uri.host ?: return null
            val port = if (uri.port > 0) uri.port else defaultPort
            val remark = uri.fragment?.takeIf { it.isNotBlank() } ?: host
            ImportedConfig(
                id = System.currentTimeMillis(),
                protocol = protocol,
                server = host,
                port = port,
                remark = remark,
                raw = text,
                createdAt = System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseSs(text: String): ImportedConfig? {
        // ss://base64(method:pass)@host:port#remark  OR  ss://base64(method:pass@host:port)#remark
        return try {
            val body = text.removePrefix("ss://")
            val hashIdx = body.indexOf('#')
            val remark = if (hashIdx > 0) java.net.URLDecoder.decode(body.substring(hashIdx + 1), "UTF-8") else ""
            val main = if (hashIdx > 0) body.substring(0, hashIdx) else body
            if (main.contains('@')) {
                val userInfo = main.substringBefore('@')
                val hostPort = main.substringAfter('@')
                val host = hostPort.substringBeforeLast(':')
                val port = hostPort.substringAfterLast(':').trim('/').toIntOrNull() ?: 8388
                ImportedConfig(System.currentTimeMillis(), "SHADOWSOCKS", host, port, remark.ifBlank { host }, text, System.currentTimeMillis())
            } else {
                val decoded = String(Base64.decode(main, Base64.DEFAULT), Charsets.UTF_8)
                val hostPort = decoded.substringAfter('@')
                val host = hostPort.substringBeforeLast(':')
                val port = hostPort.substringAfterLast(':').toIntOrNull() ?: 8388
                ImportedConfig(System.currentTimeMillis(), "SHADOWSOCKS", host, port, remark.ifBlank { host }, text, System.currentTimeMillis())
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseVmess(text: String): ImportedConfig? {
        // vmess://base64(JSON)
        return try {
            val payload = String(Base64.decode(text.removePrefix("vmess://"), Base64.DEFAULT), Charsets.UTF_8)
            val json = JSONObject(payload)
            val host = json.optString("add", "")
            if (host.isBlank()) return null
            val port = json.optInt("port", 443)
            val remark = json.optString("ps", host)
            ImportedConfig(System.currentTimeMillis(), "VMESS", host, port, remark, text, System.currentTimeMillis())
        } catch (_: Exception) {
            null
        }
    }

    private fun parseWireGuard(text: String): ImportedConfig? {
        return try {
            val endpoint = text.lines()
                .firstOrNull { it.trim().startsWith("Endpoint", ignoreCase = true) }
                ?.substringAfter('=')?.trim() ?: return null
            val host = endpoint.substringBeforeLast(':')
            val port = endpoint.substringAfterLast(':').toIntOrNull() ?: 51820
            val remark = text.lines()
                .firstOrNull { it.trim().startsWith("#", ignoreCase = false) }
                ?.trimStart('#')?.trim() ?: host
            ImportedConfig(System.currentTimeMillis(), "WIREGUARD", host, port, remark, text, System.currentTimeMillis())
        } catch (_: Exception) {
            null
        }
    }
}
