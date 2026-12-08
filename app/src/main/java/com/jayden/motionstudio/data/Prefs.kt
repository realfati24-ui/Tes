package com.jayden.motionstudio.data

import android.content.Context

/** Penyimpanan ringan: favorit dan terbaru. Semua operasi aman terhadap data rusak. */
class Prefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("jayden_motion", Context.MODE_PRIVATE)

    fun favorites(): List<String> = (sp.getString("fav", "") ?: "").split("|").filter { it.isNotEmpty() }
    fun saveFavorites(list: List<String>) { sp.edit().putString("fav", list.joinToString("|")).apply() }

    fun recents(): List<String> = (sp.getString("recent", "") ?: "").split("|").filter { it.isNotEmpty() }
    fun pushRecent(key: String): List<String> {
        val l = ArrayList<String>(); l.add(key)
        recents().forEach { if (it != key && l.size < 60) l.add(it) }
        sp.edit().putString("recent", l.joinToString("|")).apply()
        return l
    }
}
