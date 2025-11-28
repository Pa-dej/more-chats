package padej.morechats.chat

import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.text.Text
import java.util.*

class ChatWindow(
    val id: UUID = UUID.randomUUID(),
    var name: String,
    var x: Int,
    var y: Int,
    var width: Int = 200,
    var height: Int = 100,
    val filters: MutableList<ChatFilter> = mutableListOf(),
    val isMain: Boolean = false
) {
    val messages: MutableList<ChatMessage> = mutableListOf()
    var scrollOffset: Int = 0
    var unreadCount: Int = 0

    // Drag & resize state
    var isDragging: Boolean = false
    var isResizing: Boolean = false
    var dragOffsetX: Int = 0
    var dragOffsetY: Int = 0
    private var resizeStartMouseX: Int = 0
    private var resizeStartMouseY: Int = 0
    private var resizeStartWidth: Int = 0
    private var resizeStartHeight: Int = 0

    // Window state
    var isMinimized: Boolean = false
    var showHeader: Boolean = true

    // Store position before minimize
    private var savedX: Int = 0
    private var savedY: Int = 0
    private var savedWidth: Int = 0
    private var savedHeight: Int = 0

    companion object {
        const val HEADER_HEIGHT = 12
        const val RESIZE_HANDLE_SIZE = 8
        const val MIN_WIDTH = 100
        const val MIN_HEIGHT = 50
        const val MAX_MESSAGES = 100
        const val LINE_HEIGHT = 9
        const val PADDING = 4
        const val BUTTON_SIZE = 10
    }

    fun getMatchingFilter(message: Text): ChatFilter? {
        if (isMain) return null
        val messageString = message.string
        return filters.find { it.matches(messageString) }
    }

    fun addMessage(message: ChatMessage) {
        messages.add(0, message)
        if (messages.size > MAX_MESSAGES) {
            messages.removeAt(messages.lastIndex)
        }
    }

    fun render(context: DrawContext, mouseX: Int, mouseY: Int, isEditMode: Boolean) {
        if (isMinimized) return // Don't render if minimized

        val client = MinecraftClient.getInstance()
        val textRenderer = client.textRenderer

        // Background - darker when edit mode
        val bgAlpha = 0x80
        val bgColor = (bgAlpha shl 24) or 0x000000
        context.fill(x, y, x + width, y + height, bgColor)

        // Header (if shown)
        val headerHeight = if (showHeader) HEADER_HEIGHT else 0
        if (showHeader) {
            val headerColor =
                if (isMouseOverHeader(mouseX, mouseY) && isEditMode) 0xC0404040.toInt() else 0xC0202020.toInt()
            context.fill(x, y, x + width, y + HEADER_HEIGHT, headerColor)

            // Title
            context.drawText(textRenderer, name, x + 4, y + 2, 0xFFFFFF, false)

            // Buttons in edit mode
            if (isEditMode) {
                // Minimize button (-)
                val minBtnX = x + width - BUTTON_SIZE * 2 - 4
                val minBtnY = y + 1
                val minBtnHover = isMouseOverMinimizeButton(mouseX, mouseY)
                context.fill(
                    minBtnX, minBtnY, minBtnX + BUTTON_SIZE, minBtnY + BUTTON_SIZE,
                    if (minBtnHover) 0xFFFFAA00.toInt() else 0xFF666666.toInt()
                )
                context.drawText(textRenderer, "-", minBtnX + 3, minBtnY + 1, 0xFFFFFF, false)

                // Hide header button (^)
                val hideBtnX = x + width - BUTTON_SIZE - 2
                val hideBtnY = y + 1
                val hideBtnHover = isMouseOverHideHeaderButton(mouseX, mouseY)
                context.fill(
                    hideBtnX, hideBtnY, hideBtnX + BUTTON_SIZE, hideBtnY + BUTTON_SIZE,
                    if (hideBtnHover) 0xFFFFAA00.toInt() else 0xFF666666.toInt()
                )
                context.drawText(textRenderer, "^", hideBtnX + 2, hideBtnY + 1, 0xFFFFFF, false)
            }
        }

        // Resize handle (bottom-right corner)
        if (isEditMode) {
            val handleColor = if (isMouseOverResizeHandle(mouseX, mouseY)) 0xFFFFFF00.toInt() else 0xFFAAAAAA.toInt()
            context.fill(
                x + width - RESIZE_HANDLE_SIZE,
                y + height - RESIZE_HANDLE_SIZE,
                x + width,
                y + height,
                handleColor
            )

            // Show header toggle area if header is hidden
            if (!showHeader) {
                val toggleColor = if (mouseY >= y && mouseY <= y + 4 && mouseX >= x && mouseX <= x + width)
                    0xFFFFAA00.toInt() else 0xFF444444.toInt()
                context.fill(x, y, x + width, y + 4, toggleColor)
            }
        }

        // Border
        val borderColor = if (isDragging || isResizing) 0xFFFFFF00.toInt() else 0xFF404040.toInt()
        context.drawBorder(x, y, width, height, borderColor)

        // Messages
        renderMessages(context, textRenderer, headerHeight)
    }

    private fun renderMessages(
        context: DrawContext,
        textRenderer: net.minecraft.client.font.TextRenderer,
        headerHeight: Int
    ) {
        val contentY = y + headerHeight + PADDING
        val contentHeight = height - headerHeight - PADDING * 2
        val maxLines = contentHeight / LINE_HEIGHT

        context.enableScissor(
            x + PADDING,
            y + headerHeight,
            x + width - PADDING,
            y + height - PADDING
        )

        var lineY = y + height - PADDING - LINE_HEIGHT
        var linesDrawn = 0
        var messageIndex = scrollOffset

        while (linesDrawn < maxLines && messageIndex < messages.size) {
            val msg = messages[messageIndex]
            val text = msg.text

            // Word wrap
            val wrappedLines = textRenderer.wrapLines(text, width - PADDING * 2)

            for (i in wrappedLines.indices.reversed()) {
                if (linesDrawn >= maxLines) break
                if (lineY < contentY) break

                context.drawText(textRenderer, wrappedLines[i], x + PADDING, lineY, 0xFFFFFF, false)
                lineY -= LINE_HEIGHT
                linesDrawn++
            }
            messageIndex++
        }

        context.disableScissor()
    }

    fun scroll(amount: Int) {
        scrollOffset = (scrollOffset + amount).coerceIn(0, (messages.size - 1).coerceAtLeast(0))
    }

    fun getMessageAt(mouseX: Int, mouseY: Int): ChatMessage? {
        if (isMinimized) return null

        val client = MinecraftClient.getInstance()
        val textRenderer = client.textRenderer
        val headerHeight = if (showHeader) HEADER_HEIGHT else 0
        val contentY = y + headerHeight + PADDING
        val contentHeight = height - headerHeight - PADDING * 2
        val maxLines = contentHeight / LINE_HEIGHT

        // Check if mouse is in content area
        if (mouseX < x + PADDING || mouseX > x + width - PADDING) return null
        if (mouseY < contentY || mouseY > y + height - PADDING) return null

        var lineY = y + height - PADDING - LINE_HEIGHT
        var linesDrawn = 0
        var messageIndex = scrollOffset

        while (linesDrawn < maxLines && messageIndex < messages.size) {
            val msg = messages[messageIndex]
            val wrappedLines = textRenderer.wrapLines(msg.text, width - PADDING * 2)

            for (i in wrappedLines.indices.reversed()) {
                if (linesDrawn >= maxLines) break
                if (lineY < contentY) break

                // Check if mouse is on this line
                if (mouseY >= lineY && mouseY < lineY + LINE_HEIGHT) {
                    return msg
                }

                lineY -= LINE_HEIGHT
                linesDrawn++
            }
            messageIndex++
        }
        return null
    }

    fun isMouseOver(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized) return false
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height
    }

    fun isMouseOverHeader(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized || !showHeader) return false
        return mouseX >= x && mouseX <= x + width - BUTTON_SIZE * 2 - 6 && mouseY >= y && mouseY <= y + HEADER_HEIGHT
    }

    fun isMouseOverResizeHandle(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized) return false
        return mouseX >= x + width - RESIZE_HANDLE_SIZE &&
                mouseX <= x + width &&
                mouseY >= y + height - RESIZE_HANDLE_SIZE &&
                mouseY <= y + height
    }

    fun isMouseOverMinimizeButton(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized || !showHeader) return false
        val btnX = x + width - BUTTON_SIZE * 2 - 4
        val btnY = y + 1
        return mouseX >= btnX && mouseX <= btnX + BUTTON_SIZE && mouseY >= btnY && mouseY <= btnY + BUTTON_SIZE
    }

    fun isMouseOverHideHeaderButton(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized || !showHeader) return false
        val btnX = x + width - BUTTON_SIZE - 2
        val btnY = y + 1
        return mouseX >= btnX && mouseX <= btnX + BUTTON_SIZE && mouseY >= btnY && mouseY <= btnY + BUTTON_SIZE
    }

    fun isMouseOverShowHeaderArea(mouseX: Int, mouseY: Int): Boolean {
        if (isMinimized || showHeader) return false
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + 4
    }

    fun minimize() {
        if (!isMinimized) {
            savedX = x
            savedY = y
            savedWidth = width
            savedHeight = height
            isMinimized = true
        }
    }

    fun restore() {
        if (isMinimized) {
            x = savedX
            y = savedY
            width = savedWidth
            height = savedHeight
            isMinimized = false
        }
    }

    /**
     * Initialize saved position/size for minimized windows loaded from config
     */
    fun initSavedState() {
        savedX = x
        savedY = y
        savedWidth = width
        savedHeight = height
    }

    fun toggleHeader() {
        showHeader = !showHeader
    }

    fun startDrag(mouseX: Int, mouseY: Int) {
        isDragging = true
        dragOffsetX = mouseX - x
        dragOffsetY = mouseY - y
    }

    fun startResize(mouseX: Int, mouseY: Int) {
        isResizing = true
        resizeStartMouseX = mouseX
        resizeStartMouseY = mouseY
        resizeStartWidth = width
        resizeStartHeight = height
    }

    fun updateDrag(mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int, gridSize: Int = 1) {
        if (isDragging) {
            var newX = (mouseX - dragOffsetX).coerceIn(0, screenWidth - width)
            var newY = (mouseY - dragOffsetY).coerceIn(0, screenHeight - height)

            // Snap to grid if gridSize > 1
            if (gridSize > 1) {
                newX = (newX / gridSize) * gridSize
                newY = (newY / gridSize) * gridSize
            }

            x = newX
            y = newY
        }
    }

    fun updateResize(mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int, gridSize: Int = 1) {
        if (isResizing) {
            val deltaX = mouseX - resizeStartMouseX
            val deltaY = mouseY - resizeStartMouseY

            var newWidth = (resizeStartWidth + deltaX).coerceIn(MIN_WIDTH, screenWidth - x)
            var newHeight = (resizeStartHeight + deltaY).coerceIn(MIN_HEIGHT, screenHeight - y)

            // Snap to grid if gridSize > 1
            if (gridSize > 1) {
                newWidth = (newWidth / gridSize) * gridSize
                newHeight = (newHeight / gridSize) * gridSize
            }

            width = newWidth
            height = newHeight
        }
    }

    fun stopDragOrResize() {
        isDragging = false
        isResizing = false
    }

    fun resetUnread() {
        unreadCount = 0
    }

    fun incrementUnread() {
        if (!isMain) unreadCount++
    }
}
