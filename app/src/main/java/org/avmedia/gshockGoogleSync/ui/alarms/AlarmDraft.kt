package org.avmedia.gshockGoogleSync.ui.alarms

import android.content.Context
import com.google.gson.Gson
import org.avmedia.gshockGoogleSync.utils.LocalDataStorage
import org.avmedia.gshockapi.model.Alarm
import java.util.concurrent.ConcurrentHashMap

internal object AlarmDraft {
    private const val CLEARED = "\u0000"
    private val gson = Gson()
    private val cache = ConcurrentHashMap<String, String>()

    fun save(context: Context, key: String, alarms: List<Alarm>) {
        val json = gson.toJson(alarms)
        cache[key] = json
        LocalDataStorage.put(context, key, json)
    }

    fun load(context: Context, key: String): String? {
        cache[key]?.let { return it.takeUnless { value -> value == CLEARED } }
        return LocalDataStorage.get(context, key)?.also { cache.putIfAbsent(key, it) }
    }

    fun clear(context: Context, key: String) {
        cache[key] = CLEARED
        LocalDataStorage.delete(context, key)
    }

    fun encode(alarms: List<Alarm>): String = gson.toJson(alarms)

    fun decode(json: String, expectedCount: Int): List<Alarm>? = runCatching {
        gson.fromJson(json, Array<Alarm>::class.java)?.toList()?.takeIf { alarms ->
            alarms.size == expectedCount && alarms.all { it.hour in 0..23 && it.minute in 0..59 }
        }
    }.getOrNull()
}
