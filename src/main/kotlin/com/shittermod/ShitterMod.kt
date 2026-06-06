package com.shittermod

import com.shittermod.commands.ShitterCommand
import com.shittermod.data.BanDataManager
import com.shittermod.listener.ChatListener
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import org.slf4j.LoggerFactory

object ShitterMod : ClientModInitializer {
    val logger = LoggerFactory.getLogger("shittermod")
    val banDataManager = BanDataManager()

    override fun onInitializeClient() {
        logger.info("[SL] ShitterList v2.0.0 loaded. Made by qwertycry")
        banDataManager.load()
        ChatListener.register()
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            ShitterCommand.register(dispatcher)
        }
    }
}
