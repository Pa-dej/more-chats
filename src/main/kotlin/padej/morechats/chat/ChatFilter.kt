package padej.morechats.chat

enum class FilterType {
    DUPLICATE,  // Message stays in Main and is copied to this window
    REDIRECT,   // Message is removed from Main and added to this window
    HIDE        // Message is NOT added to this window (exclude filter)
}

data class ChatFilter(
    val keyword: String,
    val type: FilterType = FilterType.DUPLICATE
) {
    fun matches(message: String): Boolean {
        return message.lowercase().contains(keyword.lowercase())
    }
}
