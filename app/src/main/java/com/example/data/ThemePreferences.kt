package com.example.data

import android.content.Context

enum class ThemeMode(val label: String) {
    DARK("Midnight Salon"),
    LIGHT("Warm Parchment"),
    SYSTEM("System"),
}

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "kathaverse_prefs",
        Context.MODE_PRIVATE
    )

    fun loadThemeMode(): ThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, ThemeMode.DARK.name)
        return enumValues<ThemeMode>().firstOrNull { it.name == raw } ?: ThemeMode.DARK
    }

    fun saveThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun loadLastActiveStoryId(uid: String): String? =
        prefs.getString(activeStoryKey(uid), null)?.takeIf { it.isNotBlank() }

    fun saveLastActiveStoryId(uid: String, storyId: String?) {
        prefs.edit().apply {
            if (storyId.isNullOrBlank()) remove(activeStoryKey(uid))
            else putString(activeStoryKey(uid), storyId)
        }.apply()
    }

    fun loadDraft(uid: String, storyId: String): String =
        prefs.getString(draftKey(uid, storyId), "").orEmpty()

    fun saveDraft(uid: String, storyId: String, text: String) {
        prefs.edit().apply {
            if (text.isEmpty()) remove(draftKey(uid, storyId))
            else putString(draftKey(uid, storyId), text)
        }.apply()
    }

    fun loadScrollPosition(uid: String, storyId: String): Pair<Int, Int>? {
        val raw = prefs.getString(scrollKey(uid, storyId), null) ?: return null
        val parts = raw.split(':')
        if (parts.size != 2) return null
        val index = parts[0].toIntOrNull() ?: return null
        val offset = parts[1].toIntOrNull() ?: return null
        return if (index >= 0 && offset >= 0) index to offset else null
    }

    fun saveScrollPosition(uid: String, storyId: String, index: Int, offset: Int) {
        if (index < 0 || offset < 0) return
        prefs.edit().putString(scrollKey(uid, storyId), "$index:$offset").apply()
    }

    fun clearStorySession(uid: String, storyId: String) {
        prefs.edit()
            .remove(draftKey(uid, storyId))
            .remove(scrollKey(uid, storyId))
            .apply()
    }

    private fun activeStoryKey(uid: String) = "last_story_$uid"
    private fun draftKey(uid: String, storyId: String) = "draft_${uid}_$storyId"
    private fun scrollKey(uid: String, storyId: String) = "scroll_${uid}_$storyId"

    private companion object {
        const val KEY_THEME_MODE = "theme_mode"
    }
}
