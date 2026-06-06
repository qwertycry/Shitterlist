package com.shittermod.commands

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.IntegerArgumentType
import com.mojang.brigadier.arguments.StringArgumentType
import com.shittermod.ShitterMod
import com.shittermod.api.MojangApi
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.text.Text

object ShitterCommand {

    private const val PAGE_SIZE = 10

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>) {

        fun buildTree(root: com.mojang.brigadier.builder.LiteralArgumentBuilder<FabricClientCommandSource>) =
            root
                .executes { ctx -> showHelp(ctx.source); 1 }
                .then(literal("add")
                    .then(argument("nickname", StringArgumentType.word())
                        .executes { ctx ->
                            handleAdd(ctx.source, StringArgumentType.getString(ctx, "nickname"), "1")
                        }
                        .then(argument("reason", StringArgumentType.greedyString())
                            .executes { ctx ->
                                handleAdd(ctx.source,
                                    StringArgumentType.getString(ctx, "nickname"),
                                    StringArgumentType.getString(ctx, "reason"))
                            }
                        )
                    )
                )
                .then(literal("remove")
                    .then(argument("nickname", StringArgumentType.word())
                        .executes { ctx ->
                            handleRemove(ctx.source, StringArgumentType.getString(ctx, "nickname"))
                        }
                    )
                )
                .then(literal("list")
                    .executes { ctx -> showList(ctx.source, 1); 1 }
                    .then(argument("page", IntegerArgumentType.integer(1))
                        .executes { ctx ->
                            showList(ctx.source, IntegerArgumentType.getInteger(ctx, "page")); 1
                        }
                    )
                )
                .then(literal("parse")
                    .executes { ctx -> handleParse(ctx.source); 1 }
                )
                .then(literal("help")
                    .executes { ctx -> showHelp(ctx.source); 1 }
                )

        dispatcher.register(buildTree(literal("shitter")))
        dispatcher.register(buildTree(literal("sl")))

        // /sla <ник> [причина]
        dispatcher.register(
            literal("sla")
                .executes { ctx -> showHelp(ctx.source); 1 }
                .then(argument("nickname", StringArgumentType.word())
                    .executes { ctx ->
                        handleAdd(ctx.source, StringArgumentType.getString(ctx, "nickname"), "1")
                    }
                    .then(argument("reason", StringArgumentType.greedyString())
                        .executes { ctx ->
                            handleAdd(ctx.source,
                                StringArgumentType.getString(ctx, "nickname"),
                                StringArgumentType.getString(ctx, "reason"))
                        }
                    )
                )
        )

        // /slr <ник>
        dispatcher.register(
            literal("slr")
                .executes { ctx -> showHelp(ctx.source); 1 }
                .then(argument("nickname", StringArgumentType.word())
                    .executes { ctx ->
                        handleRemove(ctx.source, StringArgumentType.getString(ctx, "nickname"))
                    }
                )
        )

        // /sll [страница]
        dispatcher.register(
            literal("sll")
                .executes { ctx -> showList(ctx.source, 1); 1 }
                .then(argument("page", IntegerArgumentType.integer(1))
                    .executes { ctx ->
                        showList(ctx.source, IntegerArgumentType.getInteger(ctx, "page")); 1
                    }
                )
        )
    }

    private fun showHelp(source: FabricClientCommandSource) {
        source.sendFeedback(Text.literal("§4[SL] §fShitterList §7v2.0.0 by qwertycry"))
        source.sendFeedback(Text.literal("§f/sl add <nick> [reason] §7— add (aliases: /sla)"))
        source.sendFeedback(Text.literal("§f/sl remove <nick> §7— remove (aliases: /slr)"))
        source.sendFeedback(Text.literal("§f/sl list [page] §7— list 10/page (aliases: /sll)"))
        source.sendFeedback(Text.literal("§f/sl parse §7— resolve all Unknown nicknames"))
        source.sendFeedback(Text.literal("§f/sl help §7— this help"))
    }

    private fun showList(source: FabricClientCommandSource, page: Int) {
        val entries = ShitterMod.banDataManager.listEntries()
        if (entries.isEmpty()) {
            source.sendFeedback(Text.literal("§4[SL] §7List is empty.")); return
        }
        val totalPages = (entries.size + PAGE_SIZE - 1) / PAGE_SIZE
        val p = page.coerceIn(1, totalPages)
        val from = (p - 1) * PAGE_SIZE
        val to = minOf(from + PAGE_SIZE, entries.size)
        source.sendFeedback(Text.literal("§4[SL] §7Page §f$p§7/§f$totalPages §8(total: ${entries.size})"))
        entries.subList(from, to).forEachIndexed { i, entry ->
            val name = if (entry.nickname == "Unknown") "§8${entry.uuid}" else "§f${entry.nickname}"
            source.sendFeedback(Text.literal("§7${from + i + 1}. $name §8(reason: ${entry.reason})"))
        }
        if (p < totalPages)
            source.sendFeedback(Text.literal("§7Next: §f/sl list ${p + 1}"))
    }

    private fun handleAdd(source: FabricClientCommandSource, nickname: String, reason: String): Int {
        if (!nickname.matches(Regex("[A-Za-z0-9_]{1,16}"))) {
            source.sendFeedback(Text.literal("§c[SL] Invalid nickname: §f$nickname")); return 0
        }
        Thread {
            try {
                val profile = MojangApi.fetchProfile(nickname)
                if (profile == null) {
                    source.sendFeedback(Text.literal("§c[SL] Player §f$nickname §cnot found.")); return@Thread
                }
                val exists = ShitterMod.banDataManager.isBanned(profile.uuid)
                ShitterMod.banDataManager.updateEntry(profile.uuid, profile.name, reason)
                if (exists)
                    source.sendFeedback(Text.literal("§e[SL] §f${profile.name} §eupdated. §8Reason: $reason"))
                else
                    source.sendFeedback(Text.literal("§a[SL] §f${profile.name} §aadded. §8Reason: $reason"))
            } catch (e: Exception) {
                source.sendFeedback(Text.literal("§c[SL] Error: ${e.message}"))
            }
        }.also { it.isDaemon = true; it.name = "sl-add" }.start()
        return 1
    }

    private fun handleRemove(source: FabricClientCommandSource, nickname: String): Int {
        if (!nickname.matches(Regex("[A-Za-z0-9_]{1,16}"))) {
            source.sendFeedback(Text.literal("§c[SL] Invalid nickname: §f$nickname")); return 0
        }
        Thread {
            try {
                val profile = MojangApi.fetchProfile(nickname)
                if (profile == null) {
                    source.sendFeedback(Text.literal("§c[SL] Player §f$nickname §cnot found.")); return@Thread
                }
                val removed = ShitterMod.banDataManager.removeByUuid(profile.uuid)
                if (removed)
                    source.sendFeedback(Text.literal("§a[SL] §f${profile.name} §aremoved."))
                else
                    source.sendFeedback(Text.literal("§e[SL] §f${profile.name} §ewas not on the list."))
            } catch (e: Exception) {
                source.sendFeedback(Text.literal("§c[SL] Error: ${e.message}"))
            }
        }.also { it.isDaemon = true; it.name = "sl-remove" }.start()
        return 1
    }

    private fun handleParse(source: FabricClientCommandSource) {
        val unknowns = ShitterMod.banDataManager.listEntries().filter { it.nickname == "Unknown" }
        if (unknowns.isEmpty()) {
            source.sendFeedback(Text.literal("§a[SL] All nicknames already resolved!")); return
        }
        source.sendFeedback(Text.literal("§7[SL] Parsing ${unknowns.size} players... (1.5s delay)"))
        Thread {
            var resolved = 0; var failed = 0
            unknowns.forEachIndexed { i, entry ->
                try {
                    val name = MojangApi.fetchNameByUuid(entry.uuid)
                    if (name != null) {
                        ShitterMod.banDataManager.updateNickname(entry.uuid, name)
                        resolved++
                        source.sendFeedback(Text.literal("§7[${i+1}/${unknowns.size}] §a${entry.uuid} -> §f$name"))
                    } else {
                        failed++
                        source.sendFeedback(Text.literal("§7[${i+1}/${unknowns.size}] §c${entry.uuid} -> not found"))
                    }
                } catch (_: Exception) { failed++ }
                if (i < unknowns.size - 1) Thread.sleep(1500)
            }
            source.sendFeedback(Text.literal("§4[SL] §aDone! Resolved: §f$resolved §a| Not found: §f$failed"))
        }.also { it.isDaemon = true; it.name = "sl-parse" }.start()
    }
}
