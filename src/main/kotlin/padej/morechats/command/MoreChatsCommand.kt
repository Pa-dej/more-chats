package padej.morechats.command

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.suggestion.SuggestionProvider
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource
import net.minecraft.command.CommandRegistryAccess
import net.minecraft.text.Text
import padej.morechats.chat.FilterType
import padej.morechats.chat.WindowManager

object MoreChatsCommand {

    private val WINDOW_NAME_SUGGESTIONS = SuggestionProvider<FabricClientCommandSource> { _, builder ->
        WindowManager.getWindowNames().forEach { builder.suggest(it) }
        builder.buildFuture()
    }

    private val FILTER_SUGGESTIONS = SuggestionProvider<FabricClientCommandSource> { context, builder ->
        val windowName = StringArgumentType.getString(context, "chatName")
        WindowManager.getWindow(windowName)?.filters?.forEach {
            // Always wrap in quotes for StringArgumentType.string()
            builder.suggest("\"${it.keyword}\"")
        }
        builder.buildFuture()
    }

    private val FILTER_TYPE_SUGGESTIONS = SuggestionProvider<FabricClientCommandSource> { _, builder ->
        FilterType.entries.forEach { builder.suggest(it.name) }
        builder.buildFuture()
    }

    fun register(dispatcher: CommandDispatcher<FabricClientCommandSource>, registryAccess: CommandRegistryAccess) {
        dispatcher.register(
            ClientCommandManager.literal("more-chats")
                .then(
                    ClientCommandManager.literal("add")
                        .then(
                            ClientCommandManager.argument("chatName", StringArgumentType.word())
                                .executes(::executeAdd)
                        )
                )
                .then(
                    ClientCommandManager.literal("remove")
                        .then(
                            ClientCommandManager.argument("chatName", StringArgumentType.word())
                                .suggests(WINDOW_NAME_SUGGESTIONS)
                                .executes(::executeRemove)
                        )
                )
                .then(
                    ClientCommandManager.literal("list")
                        .executes(::executeList)
                )
                .then(
                    ClientCommandManager.literal("filter")
                        .then(
                            ClientCommandManager.argument("chatName", StringArgumentType.word())
                                .suggests(WINDOW_NAME_SUGGESTIONS)
                                .then(
                                    ClientCommandManager.literal("add")
                                        .then(
                                            ClientCommandManager.argument("keyword", StringArgumentType.string())
                                                // Without type - defaults to DUPLICATE
                                                .executes { context -> executeFilterAdd(context, FilterType.DUPLICATE) }
                                                .then(
                                                    ClientCommandManager.argument("type", StringArgumentType.word())
                                                        .suggests(FILTER_TYPE_SUGGESTIONS)
                                                        .executes { context ->
                                                            val typeStr = StringArgumentType.getString(context, "type")
                                                            val type = try {
                                                                FilterType.valueOf(typeStr.uppercase())
                                                            } catch (e: IllegalArgumentException) {
                                                                context.source.sendError(Text.literal("§cInvalid filter type! Use: DUPLICATE or REDIRECT"))
                                                                return@executes 0
                                                            }
                                                            executeFilterAdd(context, type)
                                                        }
                                                )
                                        )
                                )
                                .then(
                                    ClientCommandManager.literal("remove")
                                        .then(
                                            ClientCommandManager.argument("keyword", StringArgumentType.string())
                                                .suggests(FILTER_SUGGESTIONS)
                                                .executes(::executeFilterRemove)
                                        )
                                )
                                .then(
                                    ClientCommandManager.literal("list")
                                        .executes(::executeFilterList)
                                )
                        )
                )
        )
    }

    private fun executeAdd(context: CommandContext<FabricClientCommandSource>): Int {
        val chatName = StringArgumentType.getString(context, "chatName")

        if (chatName.equals(WindowManager.MAIN_WINDOW_NAME, ignoreCase = true)) {
            context.source.sendError(Text.literal("§cName '${WindowManager.MAIN_WINDOW_NAME}' is reserved!"))
            return 0
        }

        return if (WindowManager.addWindow(chatName)) {
            context.source.sendFeedback(Text.literal("§aChat window '$chatName' created! Open chat (T) to drag/resize it."))
            1
        } else {
            context.source.sendError(Text.literal("§cChat window '$chatName' already exists!"))
            0
        }
    }

    private fun executeRemove(context: CommandContext<FabricClientCommandSource>): Int {
        val chatName = StringArgumentType.getString(context, "chatName")

        if (chatName.equals(WindowManager.MAIN_WINDOW_NAME, ignoreCase = true)) {
            context.source.sendError(Text.literal("§cCannot remove '${WindowManager.MAIN_WINDOW_NAME}' window!"))
            return 0
        }

        return if (WindowManager.removeWindow(chatName)) {
            context.source.sendFeedback(Text.literal("§aChat window '$chatName' removed!"))
            1
        } else {
            context.source.sendError(Text.literal("§cChat window '$chatName' does not exist!"))
            0
        }
    }

    private fun executeList(context: CommandContext<FabricClientCommandSource>): Int {
        val windows = WindowManager.getWindows()
        context.source.sendFeedback(Text.literal("§6Chat windows:"))
        windows.forEach { window ->
            val filterCount = window.filters.size
            val status = if (window.isMain) "§7(main)" else "§7($filterCount filters)"
            val pos = "§8[${window.x}, ${window.y}]"
            context.source.sendFeedback(Text.literal("  §f- ${window.name} $status $pos"))
        }
        return 1
    }

    private fun executeFilterAdd(context: CommandContext<FabricClientCommandSource>, type: FilterType): Int {
        val chatName = StringArgumentType.getString(context, "chatName")
        val keyword = StringArgumentType.getString(context, "keyword")

        val window = WindowManager.getWindow(chatName)
        return when {
            window == null -> {
                context.source.sendError(Text.literal("§cChat window '$chatName' does not exist!"))
                0
            }
            window.isMain -> {
                context.source.sendError(Text.literal("§cCannot add filters to the ${WindowManager.MAIN_WINDOW_NAME} window!"))
                0
            }
            WindowManager.addFilter(chatName, keyword, type) -> {
                context.source.sendFeedback(Text.literal("§aFilter '$keyword' (${type.name}) added to '$chatName'!"))
                1
            }
            else -> {
                context.source.sendError(Text.literal("§cFilter '$keyword' already exists in '$chatName'!"))
                0
            }
        }
    }

    private fun executeFilterRemove(context: CommandContext<FabricClientCommandSource>): Int {
        val chatName = StringArgumentType.getString(context, "chatName")
        val keyword = StringArgumentType.getString(context, "keyword")

        return when {
            WindowManager.getWindow(chatName) == null -> {
                context.source.sendError(Text.literal("§cChat window '$chatName' does not exist!"))
                0
            }
            WindowManager.removeFilter(chatName, keyword) -> {
                context.source.sendFeedback(Text.literal("§aFilter '$keyword' removed from '$chatName'!"))
                1
            }
            else -> {
                context.source.sendError(Text.literal("§cFilter '$keyword' does not exist in '$chatName'!"))
                0
            }
        }
    }

    private fun executeFilterList(context: CommandContext<FabricClientCommandSource>): Int {
        val chatName = StringArgumentType.getString(context, "chatName")
        val window = WindowManager.getWindow(chatName)

        return if (window == null) {
            context.source.sendError(Text.literal("§cChat window '$chatName' does not exist!"))
            0
        } else {
            if (window.filters.isEmpty()) {
                context.source.sendFeedback(Text.literal("§6Window '${window.name}' has no filters."))
            } else {
                context.source.sendFeedback(Text.literal("§6Filters for '${window.name}':"))
                window.filters.forEach { filter ->
                    val typeColor = if (filter.type == FilterType.REDIRECT) "§c" else "§a"
                    val keywordDisplay = "\"${filter.keyword}\""
                    context.source.sendFeedback(Text.literal("  §f- $keywordDisplay $typeColor[${filter.type.name}]"))
                }
            }
            1
        }
    }
}
