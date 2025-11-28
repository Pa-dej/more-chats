package padej.morechats.chat

enum class FilterType {
    DUPLICATE,  // Message stays in Main and is copied to matching windows
    REDIRECT    // Message is removed from Main and only shown in matching windows
}

data class ChatFilter(
    val keyword: String,
    val type: FilterType = FilterType.DUPLICATE
) {
    fun matches(message: String): Boolean {
        return message.lowercase().contains(keyword.lowercase())
    }
}
