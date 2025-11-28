package padej.morechats.config

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import net.fabricmc.loader.api.FabricLoader
import padej.morechats.chat.FilterType
import padej.morechats.chat.WindowManager
import java.io.File

object Config {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()
    private val configFile: File = FabricLoader.getInstance().configDir.resolve("morechats.json").toFile()
    private var isLoading: Boolean = false

    data class WindowData(
        val name: String,
        val x: Int,
        val y: Int,
        val width: Int,
        val height: Int,
        val filters: List<FilterData>,
        val isMinimized: Boolean,
        val showHeader: Boolean
    )

    data class FilterData(
        val keyword: String,
        val type: String
    )

    data class ConfigData(
        val windows: List<WindowData>
    )

    fun save() {
        if (isLoading) return

        val windows = WindowManager.getWindows()
            .filter { !it.isMain }
            .map { window ->
                WindowData(
                    name = window.name,
                    x = window.x,
                    y = window.y,
                    width = window.width,
                    height = window.height,
                    filters = window.filters.map { FilterData(it.keyword, it.type.name) },
                    isMinimized = window.isMinimized,
                    showHeader = window.showHeader
                )
            }

        val mainWindow = WindowManager.getWindows().find { it.isMain }
        val mainData = mainWindow?.let {
            WindowData(
                name = WindowManager.MAIN_WINDOW_NAME,
                x = it.x,
                y = it.y,
                width = it.width,
                height = it.height,
                filters = emptyList(),
                isMinimized = it.isMinimized,
                showHeader = it.showHeader
            )
        }

        val allWindows = listOfNotNull(mainData) + windows
        val configData = ConfigData(windows = allWindows)

        try {
            configFile.parentFile?.mkdirs()
            configFile.writeText(gson.toJson(configData))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun load() {
        if (!configFile.exists()) return

        isLoading = true
        try {
            val configData = gson.fromJson(configFile.readText(), ConfigData::class.java) ?: return

            for (windowData in configData.windows) {
                if (windowData.name.equals(WindowManager.MAIN_WINDOW_NAME, ignoreCase = true)) {
                    // Update main window position/size
                    val mainWindow = WindowManager.getWindow(WindowManager.MAIN_WINDOW_NAME)
                    mainWindow?.apply {
                        x = windowData.x
                        y = windowData.y
                        width = windowData.width
                        height = windowData.height
                        isMinimized = windowData.isMinimized
                        showHeader = windowData.showHeader
                        initSavedState()
                    }
                } else {
                    // Create custom window
                    if (WindowManager.addWindow(windowData.name, windowData.x, windowData.y)) {
                        val window = WindowManager.getWindow(windowData.name)
                        window?.apply {
                            width = windowData.width
                            height = windowData.height
                            isMinimized = windowData.isMinimized
                            showHeader = windowData.showHeader
                            initSavedState()

                            // Add filters
                            for (filterData in windowData.filters) {
                                val type = try {
                                    FilterType.valueOf(filterData.type)
                                } catch (e: IllegalArgumentException) {
                                    FilterType.DUPLICATE
                                }
                                WindowManager.addFilter(windowData.name, filterData.keyword, type)
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            isLoading = false
        }
    }
}
