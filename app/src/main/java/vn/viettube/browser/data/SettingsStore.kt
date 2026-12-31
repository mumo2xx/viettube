package vn.viettube.browser.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Bookmark(val title: String, val url: String, val folder: String = "Chung")

data class HistoryEntry(val title: String, val url: String, val time: Long)

class SettingsStore(context: Context) {

    private val sp = context.getSharedPreferences("viettube_prefs", Context.MODE_PRIVATE)

    var themeMode: String
        get() = sp.getString("theme", "dark") ?: "dark"
        set(v) = sp.edit().putString("theme", v).apply()

    var accessibilityMode: Boolean
        get() = sp.getBoolean("accessibility", false)
        set(v) = sp.edit().putBoolean("accessibility", v).apply()

    var desktopMode: Boolean
        get() = sp.getBoolean("desktop", false)
        set(v) = sp.edit().putBoolean("desktop", v).apply()

    var toolbarVisible: Boolean
        get() = sp.getBoolean("toolbar", true)
        set(v) = sp.edit().putBoolean("toolbar", v).apply()

    var privateBrowsing: Boolean
        get() = sp.getBoolean("private", false)
        set(v) = sp.edit().putBoolean("private", v).apply()

    var contentFilter: Boolean
        get() = sp.getBoolean("filter", true)
        set(v) = sp.edit().putBoolean("filter", v).apply()

    var lastUrl: String
        get() = sp.getString("last_url", "") ?: ""
        set(v) = sp.edit().putString("last_url", v).apply()

    var diagEnabled: Boolean
        get() = sp.getBoolean("diag_enabled", false)
        set(v) = sp.edit().putBoolean("diag_enabled", v).apply()

    fun bookmarks(): List<Bookmark> {
        val result = ArrayList<Bookmark>()
        try {
            val arr = JSONArray(sp.getString("bookmarks", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(Bookmark(o.optString("title"), o.optString("url"), o.optString("folder", "Chung")))
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun saveBookmarks(list: List<Bookmark>) {
        val arr = JSONArray()
        for (b in list) {
            val o = JSONObject()
            o.put("title", b.title)
            o.put("url", b.url)
            o.put("folder", b.folder)
            arr.put(o)
        }
        sp.edit().putString("bookmarks", arr.toString()).apply()
    }

    fun history(): List<HistoryEntry> {
        val result = ArrayList<HistoryEntry>()
        try {
            val arr = JSONArray(sp.getString("history", "[]") ?: "[]")
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                result.add(HistoryEntry(o.optString("title"), o.optString("url"), o.optLong("time")))
            }
        } catch (_: Exception) {
        }
        return result
    }

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = JSONArray()
        for (h in list) {
            val o = JSONObject()
            o.put("title", h.title)
            o.put("url", h.url)
            o.put("time", h.time)
            arr.put(o)
        }
        sp.edit().putString("history", arr.toString()).apply()
    }
}
