package padej.morechats.chat

import net.minecraft.text.Text

data class ChatMessage(
    val text: Text,
    val timestamp: Long = System.currentTimeMillis(),
    val addedTime: Int = 0
)
