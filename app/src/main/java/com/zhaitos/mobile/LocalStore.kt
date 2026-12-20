package com.zhaitos.mobile

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal data class Entry(val url: String, val title: String)

internal class LocalStore(context: Context) {
    private val prefs = context.getSharedPreferences("zhaitos_mobile", Context.MODE_PRIVATE)
    fun read(key: String): List<Entry> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        (0 until minOf(array.length(), 300)).mapNotNull { i ->
            val row = array.optJSONObject(i) ?: return@mapNotNull null
            val url = row.optString("url")
            if (Address.isWeb(url)) Entry(url, row.optString("title").take(200)) else null
        }
    }.getOrDefault(emptyList())
    fun write(key: String, items: List<Entry>) {
        val array = JSONArray()
        items.take(300).filter { Address.isWeb(it.url) }.forEach {
            array.put(JSONObject().put("url", it.url).put("title", it.title.take(200)))
        }
        prefs.edit().putString(key, array.toString()).apply()
    }
    fun visit(entry: Entry) = write("history", listOf(entry) + read("history").filterNot { it.url == entry.url })
}
