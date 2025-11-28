package padej.morechats.chat

import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.text.Text

object WindowManager {
    private val windows = mutableListOf<ChatWindow>()
    private var activeWindow: ChatWindow? = null
    private var tickCounter = 0

    init {
        // Create main chat window
        val client = MinecraftClient.getInstance()
        val mainWindow = ChatWindow(
            name = "All",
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
        if (windows.any { it.name.equals(name, ignoreCase = true) }) return false

        val client = MinecraftClient.getInstance()
        val screenHeight = client.window.scaledHeight

        val newWindow = ChatWindow(
            name = name,
            x = x ?: (windows.size * 50 + 10),
            y = y ?: (screenHeight - 200 - windows.size * 30),
            width = 200,
            height = 120
        )
        windows.add(newWindow)
        return true
    }

    fun removeWindow(name: String): Boolean {
        val window = windows.find { it.name.equals(name, ignoreCase = true) }
        if (window == null || window.isMain) return false
        windows.remove(window)
        if (activeWindow == window) activeWindow = null
        return true
    }

    fun getWindow(name: String): ChatWindow? {
        return windows.find { it.name.equals(name, ignoreCase = true) }
    }

    fun getWindowNames(): List<String> = windows.map { it.name }

    fun addFilter(windowName: String, keyword: String): Boolean {
        val window = getWindow(windowName) ?: return false
        if (window.isMain) return false
        return window.filters.add(keyword.lowercase())
    }

    fun removeFilter(windowName: String, keyword: String): Boolean {
        val window = getWindow(windowName) ?: return false
        return window.filters.remove(keyword.lowercase())
    }

    fun onChatMessage(message: Text) {
        val chatMessage = ChatMessage(text = message, addedTime = tickCounter)

        for (window in windows) {
            if (window.shouldAddMessage(message)) {
                window.addMessage(chatMessage)
                window.incrementUnread()
            }
        }
    }

    fun render(context: DrawContext, mouseX: Int, mouseY: Int, isEditMode: Boolean) {
        val client = MinecraftClient.getInstance()
        val screenHeight = client.window.scaledHeight

        // Update main window Y position if needed
        val mainWindow = windows.find { it.isMain }
        if (mainWindow != null && mainWindow.y == 0) {
            mainWindow.y = screenHeight - mainWindow.height - 40
        }

        // Render all windows (active window last so it's on top)
        val sortedWindows = windows.sortedBy { it == activeWindow }
        for (window in sortedWindows) {
            window.render(context, mouseX, mouseY, isEditMode)
        }
    }

    fun handleMouseClick(mouseX: Int, mouseY: Int, button: Int, isEditMode: Boolean): Boolean {
        if (button != 0) return false

        // Check windows in reverse order (top to bottom)
        for (window in windows.reversed()) {
            if (window.isMouseOver(mouseX, mouseY)) {
                activeWindow = window
                window.resetUnread()

                if (isEditMode) {
                    when {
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

        for (window in windows) {
            if (window.isDragging) {
                window.updateDrag(mouseX, mouseY, screenWidth, screenHeight)
                return true
            }
            if (window.isResizing) {
                window.updateResize(mouseX, mouseY, screenWidth, screenHeight)
                return true
            }
        }
        return false
    }

    fun isAnyWindowDraggingOrResizing(): Boolean {
        return windows.any { it.isDragging || it.isResizing }
    }

    fun handleMouseRelease(mouseX: Int, mouseY: Int, button: Int): Boolean {
        var handled = false
        for (window in windows) {
            if (window.isDragging || window.isResizing) {
                window.stopDragOrResize()
                handled = true
            }
        }
        return handled
    }

    fun handleScroll(mouseX: Int, mouseY: Int, amount: Double): Boolean {
        for (window in windows.reversed()) {
            if (window.isMouseOver(mouseX, mouseY)) {
                window.scroll(if (amount > 0) -1 else 1)
                return true
            }
        }
        return false
    }

    fun isMouseOverAnyWindow(mouseX: Int, mouseY: Int): Boolean {
        return windows.any { it.isMouseOver(mouseX, mouseY) }
    }

    fun tick() {
        tickCounter++
    }

    fun getTickCounter(): Int = tickCounter
}
