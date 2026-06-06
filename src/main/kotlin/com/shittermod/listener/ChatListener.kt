package com.shittermod.listener

import com.shittermod.ShitterMod
import com.shittermod.api.MojangApi
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents
import net.minecraft.client.MinecraftClient
import net.minecraft.text.Text
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

object ChatListener {

    private val STRIP_PATTERN: Pattern = Pattern.compile("§\\w")
    private const val PF_PREFIX = "Party Finder > "
    private const val PF_SUFFIX = " joined the dungeon group!"
    private val kickCooldowns = ConcurrentHashMap<String, Long>()
    private const val COOLDOWN_MS = 5000L

    fun register() {
        ClientReceiveMessageEvents.ALLOW_GAME.register { message, _ ->
            try {
                val unformatted = STRIP_PATTERN.matcher(message.string).replaceAll("")
                handleMessage(unformatted)
            } catch (_: Exception) {}
            true
        }
    }

    private fun handleMessage(unformatted: String) {
        if (!unformatted.contains(PF_PREFIX)) return
        val afterPrefix = unformatted.substringAfter(PF_PREFIX)
        if (!afterPrefix.contains(PF_SUFFIX)) return
        val nickname = afterPrefix.substringBefore(PF_SUFFIX).trim()
        if (nickname.isEmpty() || !nickname.matches(Regex("[A-Za-z0-9_]{1,16}"))) return

        ShitterMod.logger.info("[SL] Party Finder join -> '$nickname'")
        Thread {
            try { processNickname(nickname) }
            catch (e: Exception) { ShitterMod.logger.error("[SL] Error processing '$nickname': ${e.message}") }
        }.also { it.isDaemon = true; it.name = "sl-check" }.start()
    }

    private fun processNickname(nickname: String) {
        val profile = MojangApi.fetchProfile(nickname) ?: return
        ShitterMod.logger.info("[SL] '$nickname' -> '${profile.uuid}'")
        if (!ShitterMod.banDataManager.isBanned(profile.uuid)) return

        val now = System.currentTimeMillis()
        val lastKick = kickCooldowns[profile.uuid] ?: 0L
        if (now - lastKick < COOLDOWN_MS) {
            ShitterMod.logger.info("[SL] '${profile.name}' cooldown, skipping")
            return
        }
        kickCooldowns[profile.uuid] = now

        val entry = ShitterMod.banDataManager.getEntry(profile.uuid)
        val reason = entry?.reason ?: "1"
        ShitterMod.logger.info("[SL] '${profile.name}' BANNED (reason: $reason), kicking")

        val pcMessage = if (reason.length <= 35)
            "${profile.name} is a shitter. Reason: $reason"
        else
            "${profile.name} is a shitter."

        val localMessage = if (reason.length <= 35)
            "§4[SL] §f${profile.name} §cis a shitter. §7Reason: $reason"
        else
            "§4[SL] §f${profile.name} §cis a shitter."

        val mc = MinecraftClient.getInstance()
        mc.execute {
            mc.inGameHud?.chatHud?.addMessage(Text.literal(localMessage))
        }
        Thread.sleep(800)
        mc.execute { mc.player?.networkHandler?.sendChatCommand("pc $pcMessage") }
        Thread.sleep(300)
        mc.execute { mc.player?.networkHandler?.sendChatCommand("p kick ${profile.name}") }
    }
}
