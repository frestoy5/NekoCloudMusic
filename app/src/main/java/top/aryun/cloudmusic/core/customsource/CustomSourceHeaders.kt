package top.aryun.cloudmusic.core.customsource

import java.net.URI
import java.util.concurrent.ConcurrentHashMap

/** MusicFree getMediaSource can return per-track headers; keep them for the player data source. */
object CustomSourceHeaders {
    private val exact = ConcurrentHashMap<String, Map<String, String>>()
    private val hosts = ConcurrentHashMap<String, Map<String, String>>()

    fun register(url: String, headers: Map<String, String>) {
        if (url.isBlank() || headers.isEmpty()) return
        if (exact.size > 64) exact.clear()
        if (hosts.size > 64) hosts.clear()
        val snapshot = headers.filterKeys { it.isNotBlank() }.filterValues { it.isNotBlank() }
        if (snapshot.isEmpty()) return
        exact[url] = snapshot
        val host = runCatching { URI(url).host }.getOrNull()
        if (!host.isNullOrBlank()) hosts[host.lowercase()] = snapshot
    }

    fun lookup(url: String): Map<String, String>? {
        exact[url]?.let { return it }
        val host = runCatching { URI(url).host }.getOrNull()?.lowercase()
        return host?.let { hosts[it] }
    }
}
