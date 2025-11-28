package padej.morechats.chat

import net.minecraft.client.MinecraftClient
import net.minecraft.client.gui.DrawContext
import net.minecraft.text.Text
import java.util.UUID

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

    companion object {
        const val HEADER_HEIGHT = 12
        const val RESIZE_HANDLE_SIZE = 8
        const val MIN_WIDTH = 100
        const val MIN_HEIGHT = 50
        const val MAX_MESSAGES = 100
        const val LINE_HEIGHT = 9
        const val PADDING = 4
    }

    fun getMatchingFilter(message: Text): ChatFilter? {
        if (isMain) return null
        val messageString = message.string
        return filters.find { it.matches(messageString) }
    }

    fun shouldAddMessage(message: Text): Boolean {
        if (isMain) return true
        return getMatchingFilter(message) != null
    }

    fun addMessage(message: ChatMessage) {
        messages.add(0, message)
        if (messages.size > MAX_MESSAGES) {
            messages.removeAt(messages.lastIndex)
        }
    }

    fun render(context: DrawContext, mouseX: Int, mouseY: Int, isEditMode: Boolean) {
        val client = MinecraftClient.getInstance()
        val textRenderer = client.textRenderer

        // Background
        context.fill(x, y, x + width, y + height, 0x80000000.toInt())

        // Header
        val headerColor = if (isMouseOverHeader(mouseX, mouseY) && isEditMode) 0xA0404040.toInt() else 0xA0202020.toInt()
        context.fill(x, y, x + width, y + HEADER_HEIGHT, headerColor)

        // Title
        val title = if (unreadCount > 0 && !isMain) "$name ($unreadCount)" else name
        context.drawText(textRenderer, title, x + 4, y + 2, 0xFFFFFF, false)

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
        }

        // Border
        val borderColor = if (isDragging || isResizing) 0xFFFFFF00.toInt() else 0xFF404040.toInt()
        context.drawBorder(x, y, width, height, borderColor)

        // Messages
        renderMessages(context, textRenderer)
    }

    private fun renderMessages(context: DrawContext, textRenderer: net.minecraft.client.font.TextRenderer) {
        val contentY = y + HEADER_HEIGHT + PADDING
        val contentHeight = height - HEADER_HEIGHT - PADDING * 2
        val maxLines = contentHeight / LINE_HEIGHT

        // Enable scissor to clip messages to window bounds
        val client = MinecraftClient.getInstance()
        val scale = client.window.scaleFactor

        context.enableScissor(
            x + PADDING,
            y + HEADER_HEIGHT,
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

    fun isMouseOver(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height
    }

    fun isMouseOverHeader(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + HEADER_HEIGHT
    }

    fun isMouseOverResizeHandle(mouseX: Int, mouseY: Int): Boolean {
        return mouseX >= x + width - RESIZE_HANDLE_SIZE &&
               mouseX <= x + width &&
               mouseY >= y + height - RESIZE_HANDLE_SIZE &&
               mouseY <= y + height
    }

    fun startDrag(mouseX: Int, mouseY: Int) {
        isDragging = true
        dragOffsetX = mouseX - x
        dragOffsetY = mouseY - y
    }

    fun startResize(mouseX: Int, mouseY: Int) {
        isResizing = true
        dragOffsetX = mouseX
        dragOffsetY = mouseY
    }

    fun updateDrag(mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int) {
        if (isDragging) {
            x = (mouseX - dragOffsetX).coerceIn(0, screenWidth - width)
            y = (mouseY - dragOffsetY).coerceIn(0, screenHeight - height)
        }
    }

    fun updateResize(mouseX: Int, mouseY: Int, screenWidth: Int, screenHeight: Int) {
        if (isResizing) {
            val newWidth = (width + (mouseX - dragOffsetX)).coerceIn(MIN_WIDTH, screenWidth - x)
            val newHeight = (height + (mouseY - dragOffsetY)).coerceIn(MIN_HEIGHT, screenHeight - y)
            width = newWidth
            height = newHeight
            dragOffsetX = mouseX
            dragOffsetY = mouseY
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
