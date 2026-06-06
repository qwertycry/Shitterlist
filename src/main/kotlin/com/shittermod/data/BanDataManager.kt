package com.shittermod.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import net.fabricmc.loader.api.FabricLoader
import java.io.File

data class BanEntry(
    val uuid: String,
    val nickname: String = "Unknown",
    val reason: String = "1"
)

class BanDataManager {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val dataFile: File = FabricLoader.getInstance()
        .configDir.resolve("shitters.txt").toFile()

    private val entries: MutableList<BanEntry> = mutableListOf()

    fun load() {
        if (!dataFile.exists()) { save(); return }
        try {
            val json = dataFile.readText()
            if (json.isBlank()) { save(); return }
            val array: JsonArray = JsonParser.parseString(json).asJsonArray
            entries.clear()
            val seen = mutableSetOf<String>()
            for (element in array) {
                try {
                    val obj = element.asJsonObject
                    val uuid = obj.get("uuid")?.asString ?: continue
                    val n = normalise(uuid)
                    if (n.isEmpty() || !seen.add(n)) continue
                    val nickname = obj.get("nickname")?.asString ?: "Unknown"
                    val reason   = obj.get("reason")?.asString   ?: "1"
                    entries.add(BanEntry(n, nickname, reason))
                } catch (_: Exception) { continue }
            }
        } catch (_: Exception) { entries.clear(); save() }
    }

    fun save() {
        try {
            dataFile.parentFile?.mkdirs()
            dataFile.writeText(gson.toJson(entries))
        } catch (_: Exception) {}
    }

    private fun normalise(uuid: String) = uuid.replace("-", "").lowercase().trim()

    fun isBanned(uuid: String) = entries.any { normalise(it.uuid) == normalise(uuid) }

    fun getEntry(uuid: String) = entries.find { normalise(it.uuid) == normalise(uuid) }

    fun addEntry(uuid: String, nickname: String, reason: String = "1"): Boolean {
        val n = normalise(uuid)
        if (entries.any { normalise(it.uuid) == n }) return false
        entries.add(BanEntry(n, nickname, reason))
        save(); return true
    }

    fun updateEntry(uuid: String, nickname: String, reason: String = "1") {
        val n = normalise(uuid)
        val idx = entries.indexOfFirst { normalise(it.uuid) == n }
        if (idx != -1) entries[idx] = BanEntry(n, nickname, reason)
        else entries.add(BanEntry(n, nickname, reason))
        save()
    }

    fun updateNickname(uuid: String, nickname: String): Boolean {
        val n = normalise(uuid)
        val idx = entries.indexOfFirst { normalise(it.uuid) == n }
        if (idx == -1) return false
        entries[idx] = entries[idx].copy(nickname = nickname)
        save(); return true
    }

    fun removeByUuid(uuid: String): Boolean {
        val removed = entries.removeIf { normalise(it.uuid) == normalise(uuid) }
        if (removed) save()
        return removed
    }

    fun listEntries(): List<BanEntry> = entries.toList()
}
