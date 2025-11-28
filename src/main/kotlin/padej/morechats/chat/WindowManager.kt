package padej.morechats.chat

import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.text.Text
import org.lwjgl.glfw.GLFW
import padej.morechats.config.Config

object WindowManager {
    const val MAIN_WINDOW_NAME = "Main"
    private const val TASKBAR_HEIGHT = 14
    private const val TASKBAR_ITEM_WIDTH = 50
    private const val TASKBAR_ITEM_SPACING = 2
    private const val TASKBAR_PADDING = 4

    private val windows = mutableListOf<ChatWindow>()
    private var activeWindow: ChatWindow? = null
    private var tickCounter = 0

    // Taskbar item bounds for click detection
    private data class TaskbarItemBounds(val window: ChatWindow, val x: Int, val y: Int, val width: Int, val height: Int) {
        fun contains(mouseX: Int, mouseY: Int): Boolean {
            return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height
        }
    }
    private var taskbarItems = mutableListOf<TaskbarItemBounds>()

    init {
        // Create main chat window
        val mainWindow = ChatWindow(
            name = MAIN_WINDOW_NAME,
            x = 2,
            y = 0, // Will be set properly on first render
            width = 320,
            height = 180,
            isMain = true
        )
        windows.add(mainWindow)
    }

    fun getWindows(): List<ChatWindow> = windows.toList()

    fun addWindow(name: String, x: Int? = null, y: Int? = null): Boolean {
        // Reserve "Main" name
        if (name.equals(MAIN_WINDOW_NAME, ignoreCase = true)) return false
        if (windows.any { it.name.equals(name, ignoreCase = true) }) return false

        val defaultY = MinecraftClient.getInstance()?.window?.scaledHeight?.let {
            it - 200 - windows.size * 30
        } ?: 100

        val newWindow = ChatWindow(
            name = name,
            x = x ?: (windows.size * 50 + 10),
            y = y ?: defaultY,
            width = 200,
            height = 120
        )
        windows.add(newWindow)
        Config.save()
        return true
    }

    fun removeWindow(name: String): Boolean {
        val window = windows.find { it.name.equals(name, ignoreCase = true) }
        if (window == null || window.isMain) return false
        windows.remove(window)
        if (activeWindow == window) activeWindow = null
        Config.save()
        return true
    }

    fun getWindow(name: String): ChatWindow? {
        return windows.find { it.name.equals(name, ignoreCase = true) }
    }

    fun getWindowNames(): List<String> = windows.map { it.name }

    fun addFilter(windowName: String, keyword: String, type: FilterType = FilterType.DUPLICATE): Boolean {
        val window = getWindow(windowName) ?: return false
        if (window.isMain) return false
        // Check if filter with same keyword already exists
        if (window.filters.any { it.keyword.equals(keyword, ignoreCase = true) }) return false
        window.filters.add(ChatFilter(keyword.lowercase(), type))
        Config.save()
        return true
    }

    fun removeFilter(windowName: String, keyword: String): Boolean {
        val window = getWindow(windowName) ?: return false
        val removed = window.filters.removeIf { it.keyword.equals(keyword, ignoreCase = true) }
        if (removed) Config.save()
        return removed
    }

    /**
     * Process incoming chat message.
     * @return true if message should be shown in vanilla chat (Main), false if redirected
     */
    fun onChatMessage(message: Text): Boolean {
        val chatMessage = ChatMessage(text = message, addedTime = tickCounter)
        val mainWindow = windows.find { it.isMain }
        var shouldShowInMain = true

        // Check all non-main windows for matching filters
        for (window in windows) {
            if (window.isMain) continue

            val matchingFilter = window.getMatchingFilter(message)
            if (matchingFilter != null) {
                when (matchingFilter.type) {
                    FilterType.HIDE -> {
                        // HIDE means don't add to THIS window (exclusion filter)
                        // Do nothing - message is excluded from this window
                    }
                    FilterType.REDIRECT -> {
                        window.addMessage(chatMessage)
                        window.incrementUnread()
                        shouldShowInMain = false
                    }
                    FilterType.DUPLICATE -> {
                        window.addMessage(chatMessage)
                        window.incrementUnread()
                    }
                }
            }
        }

        // Add to Main window only if not redirected
        if (shouldShowInMain && mainWindow != null) {
            mainWindow.addMessage(chatMessage)
        }

        return shouldShowInMain
    }

    fun render(context: DrawContext, mouseX: Int, mouseY: Int, isEditMode: Boolean) {
        val client = MinecraftClient.getInstance()
        val screenHeight = client.window.scaledHeight

        // Update main window Y position if needed
        val mainWindow = windows.find { it.isMain }
        if (mainWindow != null && mainWindow.y == 0) {
            mainWindow.y = screenHeight - mainWindow.height - 40
        }

        // Render all non-minimized windows (active window last so it's on top)
        val sortedWindows = windows.filter { !it.isMinimized }.sortedBy { it == activeWindow }
        for (window in sortedWindows) {
            window.render(context, mouseX, mouseY, isEditMode)
        }

        // Render taskbar for minimized windows (only in edit mode)
        if (isEditMode) {
            renderTaskbar(context, mouseX, mouseY)
        }
    }

    private fun renderTaskbar(context: DrawContext, mouseX: Int, mouseY: Int) {
        val minimizedWindows = windows.filter { it.isMinimized }
        if (minimizedWindows.isEmpty()) return

        val client = MinecraftClient.getInstance()
        val textRenderer = client.textRenderer
        val screenWidth = client.window.scaledWidth

        taskbarItems.clear()

        // Calculate taskbar width
        val totalWidth = minimizedWindows.size * (TASKBAR_ITEM_WIDTH + TASKBAR_ITEM_SPACING) - TASKBAR_ITEM_SPACING + TASKBAR_PADDING * 2
        val taskbarX = (screenWidth - totalWidth) / 2
        val taskbarY = TASKBAR_PADDING

        // Taskbar background
        context.fill(taskbarX, taskbarY, taskbarX + totalWidth, taskbarY + TASKBAR_HEIGHT, 0xE0202020.toInt())
        context.drawBorder(taskbarX, taskbarY, totalWidth, TASKBAR_HEIGHT, 0xFF404040.toInt())

        // Render taskbar items
        var itemX = taskbarX + TASKBAR_PADDING
        for (window in minimizedWindows) {
            val isHovered = mouseX >= itemX && mouseX <= itemX + TASKBAR_ITEM_WIDTH &&
                           mouseY >= taskbarY && mouseY <= taskbarY + TASKBAR_HEIGHT

            // Item background
            val itemColor = if (isHovered) 0xFF505050.toInt() else 0xFF303030.toInt()
            context.fill(itemX, taskbarY + 2, itemX + TASKBAR_ITEM_WIDTH, taskbarY + TASKBAR_HEIGHT - 2, itemColor)

            // Item text (truncated name)
            context.drawText(textRenderer, window.name.take(6), itemX + 2, taskbarY + 3, 0xFFFFFFFF.toInt(), false)

            // Store bounds for click detection
            taskbarItems.add(TaskbarItemBounds(window, itemX, taskbarY, TASKBAR_ITEM_WIDTH, TASKBAR_HEIGHT))

            itemX += TASKBAR_ITEM_WIDTH + TASKBAR_ITEM_SPACING
        }
    }

    fun handleMouseClick(mouseX: Int, mouseY: Int, button: Int, isEditMode: Boolean): Boolean {
        // Handle Ctrl+RMB to copy message
        if (button == 1) {
            val client = MinecraftClient.getInstance()
            val windowHandle = client.window.handle
            val ctrlPressed = GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_LEFT_CONTROL) == GLFW.GLFW_PRESS ||
                              GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS

            if (ctrlPressed) {
                for (window in windows.reversed()) {
                    if (window.isMinimized) continue
                    val result = window.getMessageAt(mouseX, mouseY)
                    if (result != null) {
                        // Remove formatting codes (§X)
                        val plainText = result.message.text.string.replace(Regex("§[0-9a-fk-or]"), "")
                        client.keyboard.clipboard = plainText
                        window.onMessageCopied(result.index)
                        return true
                    }
                }
            }
            return false
        }

        if (button != 0) return false

        // Check taskbar clicks first (in edit mode)
        if (isEditMode) {
            for (item in taskbarItems) {
                if (item.contains(mouseX, mouseY)) {
                    item.window.restore()
                    activeWindow = item.window
                    Config.save()
                    return true
                }
            }
        }

        // Check windows in reverse order (top to bottom)
        for (window in windows.reversed()) {
            if (window.isMinimized) continue

            if (window.isMouseOver(mouseX, mouseY)) {
                activeWindow = window
                window.resetUnread()

                if (isEditMode) {
                    when {
                        window.isMouseOverMinimizeButton(mouseX, mouseY) -> {
                            window.minimize()
                            Config.save()
                            return true
                        }
                        window.isMouseOverHideHeaderButton(mouseX, mouseY) -> {
                            window.toggleHeader()
                            Config.save()
                            return true
                        }
                        window.isMouseOverShowHeaderArea(mouseX, mouseY) -> {
                            window.toggleHeader()
                            Config.save()
                            return true
                        }
                        window.isMouseOverResizeHandle(mouseX, mouseY) -> {
                            window.startResize(mouseX, mouseY)
                            return true
                        }
                        window.isMouseOverHeader(mouseX, mouseY) -> {
                            window.startDrag(mouseX, mouseY)
                            return true
                        }
                    }
                }
                // Don't consume click if not on header/resize - let chat input work
                return false
            }
        }
        return false
    }

    fun handleMouseDrag(mouseX: Int, mouseY: Int): Boolean {
        val client = MinecraftClient.getInstance()
        val screenWidth = client.window.scaledWidth
        val screenHeight = client.window.scaledHeight
        val windowHandle = client.window.handle

        // Determine grid size based on modifier keys
        val gridSize = when (GLFW.GLFW_PRESS) {
            GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_LEFT_ALT),
            GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_RIGHT_ALT) -> 5
            GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_LEFT_CONTROL),
            GLFW.glfwGetKey(windowHandle, GLFW.GLFW_KEY_RIGHT_CONTROL) -> 10
            else -> 1
        }

        for (window in windows) {
            if (window.isDragging) {
                window.updateDrag(mouseX, mouseY, screenWidth, screenHeight, gridSize)
                return true
            }
            if (window.isResizing) {
                window.updateResize(mouseX, mouseY, screenWidth, screenHeight, gridSize)
                return true
            }
        }
        return false
    }

    fun isAnyWindowDraggingOrResizing(): Boolean {
        return windows.any { it.isDragging || it.isResizing }
    }

    fun handleMouseRelease(): Boolean {
        var handled = false
        for (window in windows) {
            if (window.isDragging || window.isResizing) {
                window.stopDragOrResize()
                handled = true
            }
        }
        if (handled) Config.save()
        return handled
    }

    fun handleScroll(mouseX: Int, mouseY: Int, amount: Double): Boolean {
        for (window in windows.reversed()) {
            if (!window.isMinimized && window.isMouseOver(mouseX, mouseY)) {
                window.scroll(if (amount > 0) 1 else -1)
                return true
            }
        }
        return false
    }
}
