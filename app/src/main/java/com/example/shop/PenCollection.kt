package com.example.shop

import android.content.Context

/**
 * Immutable snapshot of owned & equipped pens and desk themes.
 */
data class PenCollection(
    val ownedPenIds: Set<String> = setOf(PenCatalog.CLASSIC_BALL_PEN_ID),
    val equippedPenId: String = PenCatalog.CLASSIC_BALL_PEN_ID,
    val ownedThemeIds: Set<String> = setOf(ThemeCatalog.CLASSROOM_DESK_ID),
    val equippedThemeId: String = ThemeCatalog.CLASSROOM_DESK_ID
) {
    fun isPenOwned(penId: String): Boolean = penId in ownedPenIds
    fun isPenEquipped(penId: String): Boolean = equippedPenId == penId
    fun isThemeOwned(themeId: String): Boolean = themeId in ownedThemeIds
    fun isThemeEquipped(themeId: String): Boolean = equippedThemeId == themeId

    /**
     * Protects stored collection data against accidental corruption or unknown/deleted catalog IDs.
     */
    fun sanitized(
        penCatalog: PenCatalog,
        themeCatalog: ThemeCatalog
    ): PenCollection {
        val validPens = penCatalog.validIds()
        val validThemes = themeCatalog.validIds()

        val safeOwnedPens = (ownedPenIds.intersect(validPens) + penCatalog.defaultPenId)
        val safeEquippedPen = if (equippedPenId in safeOwnedPens) equippedPenId else penCatalog.defaultPenId

        val safeOwnedThemes = (ownedThemeIds.intersect(validThemes) + themeCatalog.defaultThemeId)
        val safeEquippedTheme = if (equippedThemeId in safeOwnedThemes) equippedThemeId else themeCatalog.defaultThemeId

        return PenCollection(
            ownedPenIds = safeOwnedPens,
            equippedPenId = safeEquippedPen,
            ownedThemeIds = safeOwnedThemes,
            equippedThemeId = safeEquippedTheme
        )
    }
}

/**
 * Lightweight local persistence contract for owned & equipped pens and desk themes.
 */
interface ShopPersistence {
    fun loadCollection(): PenCollection
    fun saveCollection(collection: PenCollection)
}

class InMemoryShopPersistence(
    initialCollection: PenCollection = PenCollection()
) : ShopPersistence {
    private var stored: PenCollection = initialCollection

    override fun loadCollection(): PenCollection = stored

    override fun saveCollection(collection: PenCollection) {
        stored = collection
    }
}

class SharedPreferencesShopPersistence(
    context: Context
) : ShopPersistence {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    override fun loadCollection(): PenCollection {
        val ownedPens = prefs.getStringSet(KEY_OWNED_PENS, null)
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: setOf(PenCatalog.CLASSIC_BALL_PEN_ID)

        val equippedPen = prefs.getString(KEY_EQUIPPED_PEN, PenCatalog.CLASSIC_BALL_PEN_ID)
            ?.takeIf { it.isNotBlank() }
            ?: PenCatalog.CLASSIC_BALL_PEN_ID

        val ownedThemes = prefs.getStringSet(KEY_OWNED_THEMES, null)
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: setOf(ThemeCatalog.CLASSROOM_DESK_ID)

        val equippedTheme = prefs.getString(KEY_EQUIPPED_THEME, ThemeCatalog.CLASSROOM_DESK_ID)
            ?.takeIf { it.isNotBlank() }
            ?: ThemeCatalog.CLASSROOM_DESK_ID

        return PenCollection(
            ownedPenIds = ownedPens,
            equippedPenId = equippedPen,
            ownedThemeIds = ownedThemes,
            equippedThemeId = equippedTheme
        )
    }

    override fun saveCollection(collection: PenCollection) {
        prefs.edit()
            .putStringSet(KEY_OWNED_PENS, collection.ownedPenIds.toSet())
            .putString(KEY_EQUIPPED_PEN, collection.equippedPenId)
            .putStringSet(KEY_OWNED_THEMES, collection.ownedThemeIds.toSet())
            .putString(KEY_EQUIPPED_THEME, collection.equippedThemeId)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "pen_fight_shop_prefs"
        private const val KEY_OWNED_PENS = "owned_pen_ids"
        private const val KEY_EQUIPPED_PEN = "equipped_pen_id"
        private const val KEY_OWNED_THEMES = "owned_theme_ids"
        private const val KEY_EQUIPPED_THEME = "equipped_theme_id"
    }
}
