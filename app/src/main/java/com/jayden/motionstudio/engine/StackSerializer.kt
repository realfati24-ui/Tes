package com.jayden.motionstudio.engine

import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicLong

/** Simpan/muat effect stack sebagai JSON. ID yang tidak dikenal dilewati; field baru bersifat opsional. */
object StackSerializer {
    private val counter = AtomicLong(1)
    fun nextUid(): Long = counter.getAndIncrement()

    fun encode(list: List<StackItem>): String {
        val arr = JSONArray()
        list.forEach {
            arr.put(
                JSONObject().put("k", it.kind.name).put("id", it.refId)
                    .put("i", it.intensity.toDouble()).put("e", it.enabled)
                    .put("x", it.posX.toDouble()).put("y", it.posY.toDouble())
                    .put("s", it.size.toDouble()).put("r", it.rotation.toDouble())
            )
        }
        return JSONObject().put("v", 2).put("stack", arr).toString()
    }

    /** resolveName(kind, id) -> nama tampilan, atau null jika ID tidak ada di katalog. */
    fun decode(json: String, resolveName: (StackItem.Kind, String) -> String?): List<StackItem> {
        val out = ArrayList<StackItem>()
        val arr = JSONObject(json).getJSONArray("stack")
        for (n in 0 until arr.length()) {
            val o = arr.optJSONObject(n) ?: continue
            val kind = runCatching { StackItem.Kind.valueOf(o.getString("k")) }.getOrNull() ?: continue
            val id = o.optString("id")
            if (id.isEmpty()) continue
            val name = resolveName(kind, id) ?: continue
            out.add(
                StackItem(
                    uid = nextUid(), kind = kind, refId = id, name = name,
                    intensity = o.optDouble("i", 1.0).toFloat().coerceIn(0f, 1f),
                    enabled = o.optBoolean("e", true),
                    posX = o.optDouble("x", 0.0).toFloat().coerceIn(-1.5f, 1.5f),
                    posY = o.optDouble("y", 0.0).toFloat().coerceIn(-1.5f, 1.5f),
                    size = o.optDouble("s", 0.3).toFloat().coerceIn(0.03f, 2f),
                    rotation = o.optDouble("r", 0.0).toFloat()
                )
            )
        }
        return out
    }
}
