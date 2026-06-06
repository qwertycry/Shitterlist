package com.shittermod.api

import com.google.gson.JsonParser
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class MojangProfile(val uuid: String, val name: String)

object MojangApi {
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(7))
        .build()

    fun fetchProfile(username: String): MojangProfile? {
        if (username.isBlank()) return null
        return try {
            val req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/${username.trim()}"))
                .timeout(Duration.ofSeconds(7))
                .GET().build()
            val res = client.send(req, HttpResponse.BodyHandlers.ofString())
            if (res.statusCode() != 200) return null
            val json = JsonParser.parseString(res.body()).asJsonObject
            val uuid = json.get("id")?.asString?.lowercase() ?: return null
            val name = json.get("name")?.asString ?: username.trim()
            MojangProfile(uuid, name)
        } catch (_: Exception) { null }
    }

    fun fetchNameByUuid(uuid: String): String? {
        if (uuid.isBlank()) return null
        val clean = uuid.replace("-", "").lowercase()
        if (clean.length != 32) return null
        val formatted = "${clean.substring(0,8)}-${clean.substring(8,12)}-${clean.substring(12,16)}-${clean.substring(16,20)}-${clean.substring(20)}"
        return try {
            val req = HttpRequest.newBuilder()
                .uri(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/$formatted"))
                .timeout(Duration.ofSeconds(7))
                .GET().build()
            val res = client.send(req, HttpResponse.BodyHandlers.ofString())
            if (res.statusCode() != 200) return null
            val json = JsonParser.parseString(res.body()).asJsonObject
            json.get("name")?.asString
        } catch (_: Exception) { null }
    }
}
