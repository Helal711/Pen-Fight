package com.example.shop

/**
 * Bundled realistic photographic desk texture categories stored in `res/drawable/`.
 * Each of the 12 DeskThemes maps to a real top-down photographic texture plus a
 * calibrated surface lighting/tone overlay and an optional per-theme override asset name.
 */
enum class DeskTexturePreset {
    CLASSIC_CLASSROOM_WOOD,
    LIBRARY_MAHOGANY,
    MODERN_OFFICE_OAK,
    SCIENCE_LAB_EPOXY,
    EXECUTIVE_WALNUT,
    ART_STUDIO_BIRCH
}

/**
 * Pure color & lighting descriptor paired with photographic desk textures across
 * HomeScreen, ArenaStageScreen, and Shop previews.
 * Changing desk themes NEVER alters DeskBounds or GamePhysics coordinates.
 */
data class DeskThemePalette(
    val outerWoodDeepHex: Long,
    val outerWoodMidHex: Long,
    val surfaceOverlayTopHex: Long,
    val surfaceOverlayMidHex: Long,
    val surfaceOverlayBottomHex: Long,
    val borderAccentHex: Long,
    val plankTintAlpha: Float,
    val previewBaseHex: Long,
    val previewStripeHex: Long
)

data class DeskTheme(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val descriptionEn: String,
    val descriptionBn: String,
    val rarity: PenRarity = PenRarity.COMMON,
    val priceCoins: Int,
    val palette: DeskThemePalette,
    val texturePreset: DeskTexturePreset = DeskTexturePreset.CLASSIC_CLASSROOM_WOOD,
    val preferredAssetName: String = "img_desk_$id"
) {
    val isFree: Boolean
        get() = priceCoins <= 0
}

/**
 * Expanded Phase 9 realistic desk theme catalog (12 distinct desk surfaces).
 * Preserves all 4 original theme IDs (`classroom_desk`, `library_desk`, `canteen_desk`,
 * `retro_desk`) so previously purchased and equipped themes persist seamlessly.
 */
class ThemeCatalog(
    val themes: List<DeskTheme> = defaultThemes()
) {
    val defaultThemeId: String = themes.firstOrNull { it.isFree }?.id ?: CLASSROOM_DESK_ID

    fun findById(id: String): DeskTheme? = themes.firstOrNull { it.id == id }

    fun resolveOrDefault(id: String): DeskTheme = findById(id) ?: themes.first()

    fun validIds(): Set<String> = themes.map { it.id }.toSet()

    companion object {
        // Original 4 IDs preserved verbatim for backward-compatible persistence
        const val CLASSROOM_DESK_ID = "classroom_desk"
        const val LIBRARY_DESK_ID = "library_desk"
        const val CANTEEN_DESK_ID = "canteen_desk"
        const val RETRO_DESK_ID = "retro_desk"

        // 8 new realistic desk theme IDs (total 12)
        const val OLD_WOODEN_DESK_ID = "old_wooden_desk"
        const val MODERN_CLASSROOM_ID = "modern_classroom"
        const val SCIENCE_LABORATORY_ID = "science_laboratory"
        const val ART_STUDIO_ID = "art_studio"
        const val MODERN_OFFICE_DESK_ID = "modern_office_desk"
        const val EXAMINATION_HALL_ID = "examination_hall"
        const val RAINY_WINDOW_DESK_ID = "rainy_window_desk"
        const val EXECUTIVE_DESK_ID = "executive_desk"

        fun defaultThemes(): List<DeskTheme> = listOf(
            // 1. Classroom Desk (FREE — default Main Theme, existing ID preserved)
            DeskTheme(
                id = CLASSROOM_DESK_ID,
                nameEn = "Classroom Desk",
                nameBn = "ক্লাসরুম ডেস্ক",
                descriptionEn = "Sunlit school classroom with chalkboard, student chairs, and a central honey-oak desk.",
                descriptionBn = "ব্ল্যাকবোর্ড, জানালা ও ছাত্রদের চেয়ারে ঘেরা স্কুল ক্লাসরুমের কেন্দ্রীয় কাঠের ডেস্ক।",
                rarity = PenRarity.COMMON,
                priceCoins = 0,
                texturePreset = DeskTexturePreset.CLASSIC_CLASSROOM_WOOD,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF3E2414,
                    outerWoodMidHex = 0xFF5A351D,
                    surfaceOverlayTopHex = 0x1F1E120A,
                    surfaceOverlayMidHex = 0x05000000,
                    surfaceOverlayBottomHex = 0x241A1008,
                    borderAccentHex = 0x99DFB07D,
                    plankTintAlpha = 0f,
                    previewBaseHex = 0xFFB87F49,
                    previewStripeHex = 0xFF8C5832
                )
            ),
            // 2. Old Wooden Desk
            DeskTheme(
                id = OLD_WOODEN_DESK_ID,
                nameEn = "Old Wooden Desk",
                nameBn = "পুরোনো কাঠের ডেস্ক",
                descriptionEn = "Vintage wooden classroom with slate chalkboard and an aged central teak desk.",
                descriptionBn = "পুরোনো ব্ল্যাকবোর্ড ও ঐতিহ্যবাহী বেঞ্চে ঘেরা গাঢ় সেগুন কাঠের কেন্দ্রীয় ডেস্ক।",
                rarity = PenRarity.COMMON,
                priceCoins = 200,
                texturePreset = DeskTexturePreset.CLASSIC_CLASSROOM_WOOD,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF2B180D,
                    outerWoodMidHex = 0xFF452715,
                    surfaceOverlayTopHex = 0x221B0F08,
                    surfaceOverlayMidHex = 0x05000000,
                    surfaceOverlayBottomHex = 0x28150B06,
                    borderAccentHex = 0x99C4A074,
                    plankTintAlpha = 0.08f,
                    previewBaseHex = 0xFF7B4E2D,
                    previewStripeHex = 0xFF5A371E
                )
            ),
            // 3. Modern Classroom
            DeskTheme(
                id = MODERN_CLASSROOM_ID,
                nameEn = "Modern Classroom",
                nameBn = "মডার্ন ক্লাসরুম",
                descriptionEn = "Contemporary daylight classroom with whiteboard and a central light-maple study table.",
                descriptionBn = "হোয়াইটবোর্ড ও উজ্জ্বল জানালাসহ আধুনিক ক্লাসরুমের কেন্দ্রীয় ম্যাপল স্টাডি ডেস্ক।",
                rarity = PenRarity.COMMON,
                priceCoins = 250,
                texturePreset = DeskTexturePreset.MODERN_OFFICE_OAK,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF544738,
                    outerWoodMidHex = 0xFF786652,
                    surfaceOverlayTopHex = 0x1A241E17,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x20221C16,
                    borderAccentHex = 0xB3E8D3B8,
                    plankTintAlpha = 0.04f,
                    previewBaseHex = 0xFFD9C3A8,
                    previewStripeHex = 0xFFC4AA8C
                )
            ),
            // 4. Library Desk (existing ID preserved)
            DeskTheme(
                id = LIBRARY_DESK_ID,
                nameEn = "Library Desk",
                nameBn = "লাইব্রেরি ডেস্ক",
                descriptionEn = "Quiet school library lined with warm bookshelves around a central mahogany study table.",
                descriptionBn = "বইয়ের তাকে ঘেরা শান্ত স্কুল লাইব্রেরির কেন্দ্রীয় মেহগনি স্টাডি টেবিল।",
                rarity = PenRarity.RARE,
                priceCoins = 500,
                texturePreset = DeskTexturePreset.LIBRARY_MAHOGANY,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF28130A,
                    outerWoodMidHex = 0xFF422012,
                    surfaceOverlayTopHex = 0x201B0B05,
                    surfaceOverlayMidHex = 0x05000000,
                    surfaceOverlayBottomHex = 0x26180904,
                    borderAccentHex = 0xA6E5B975,
                    plankTintAlpha = 0.06f,
                    previewBaseHex = 0xFF6B3922,
                    previewStripeHex = 0xFF472213
                )
            ),
            // 5. Science Laboratory
            DeskTheme(
                id = SCIENCE_LABORATORY_ID,
                nameEn = "Science Laboratory",
                nameBn = "সায়েন্স ল্যাবরেটরি",
                descriptionEn = "School science lab with glassware counters and a central matte epoxy lab table.",
                descriptionBn = "ল্যাব যন্ত্রপাতি ও স্টুলে ঘেরা সায়েন্স ল্যাবরেটরির কেন্দ্রীয় ইপক্সি টেবিল।",
                rarity = PenRarity.RARE,
                priceCoins = 550,
                texturePreset = DeskTexturePreset.SCIENCE_LAB_EPOXY,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF1A1F24,
                    outerWoodMidHex = 0xFF2B323A,
                    surfaceOverlayTopHex = 0x1E12171D,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x2610141A,
                    borderAccentHex = 0xA694A3B8,
                    plankTintAlpha = 0.04f,
                    previewBaseHex = 0xFF444B53,
                    previewStripeHex = 0xFF333940
                )
            ),
            // 6. Art Studio
            DeskTheme(
                id = ART_STUDIO_ID,
                nameEn = "Art Studio",
                nameBn = "আর্ট স্টুডিও",
                descriptionEn = "Sunlit school art room with easels, paint shelves, and a central pale-birch worktable.",
                descriptionBn = "ইজেল, রঙের তাক ও স্টুলে ঘেরা আর্ট স্টুডিওর কেন্দ্রীয় বার্চ কাঠের টেবিল।",
                rarity = PenRarity.RARE,
                priceCoins = 600,
                texturePreset = DeskTexturePreset.ART_STUDIO_BIRCH,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF634E3A,
                    outerWoodMidHex = 0xFF8A7056,
                    surfaceOverlayTopHex = 0x1C2B2118,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x222A2017,
                    borderAccentHex = 0xB3EBD8BF,
                    plankTintAlpha = 0.04f,
                    previewBaseHex = 0xFFE5CEB2,
                    previewStripeHex = 0xFFD2B594
                )
            ),
            // 7. Examination Hall
            DeskTheme(
                id = EXAMINATION_HALL_ID,
                nameEn = "Examination Hall",
                nameBn = "পরীক্ষার হল",
                descriptionEn = "Orderly examination room with front clock, quiet aisles, and a central student desk.",
                descriptionBn = "দেয়ালঘড়ি ও সারিবদ্ধ ডেস্কে ঘেরা পরীক্ষার হলের কেন্দ্রীয় ছাত্র ডেস্ক।",
                rarity = PenRarity.RARE,
                priceCoins = 650,
                texturePreset = DeskTexturePreset.MODERN_OFFICE_OAK,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF3B4046,
                    outerWoodMidHex = 0xFF565D66,
                    surfaceOverlayTopHex = 0x1C20262C,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x221E242A,
                    borderAccentHex = 0xA6CBD5E1,
                    plankTintAlpha = 0.05f,
                    previewBaseHex = 0xFFD9CBB8,
                    previewStripeHex = 0xFFB8A995
                )
            ),
            // 8. Canteen Desk (existing ID preserved)
            DeskTheme(
                id = CANTEEN_DESK_ID,
                nameEn = "Canteen Desk",
                nameBn = "ক্যান্টিন ডেস্ক",
                descriptionEn = "Sunlit school canteen with serving counter, benches, and a central maple table.",
                descriptionBn = "টিফিন ব্রেকে আড্ডার স্কুল ক্যান্টিনের বেঞ্চে ঘেরা কেন্দ্রীয় কাঠের টেবিল।",
                rarity = PenRarity.RARE,
                priceCoins = 700,
                texturePreset = DeskTexturePreset.ART_STUDIO_BIRCH,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF633E22,
                    outerWoodMidHex = 0xFF875832,
                    surfaceOverlayTopHex = 0x1C2E1B0D,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x242A180B,
                    borderAccentHex = 0xB3F5DFC2,
                    plankTintAlpha = 0.05f,
                    previewBaseHex = 0xFFD9AE76,
                    previewStripeHex = 0xFFC08E52
                )
            ),
            // 9. Modern Office Desk
            DeskTheme(
                id = MODERN_OFFICE_DESK_ID,
                nameEn = "Modern Office Desk",
                nameBn = "মডার্ন অফিস ডেস্ক",
                descriptionEn = "Sleek glass-windowed professional office with a central Scandinavian ash desk.",
                descriptionBn = "কাচের জানালা ও আধুনিক চেয়ারে ঘেরা অফিস রুমের কেন্দ্রীয় অ্যাশ-উড ডেস্ক।",
                rarity = PenRarity.EPIC,
                priceCoins = 950,
                texturePreset = DeskTexturePreset.MODERN_OFFICE_OAK,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF2E343B,
                    outerWoodMidHex = 0xFF48515C,
                    surfaceOverlayTopHex = 0x1C1E242B,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x241B2128,
                    borderAccentHex = 0xA6D1DCE8,
                    plankTintAlpha = 0.05f,
                    previewBaseHex = 0xFFC8BEB2,
                    previewStripeHex = 0xFFAFA599
                )
            ),
            // 10. Retro Desk (existing ID preserved)
            DeskTheme(
                id = RETRO_DESK_ID,
                nameEn = "Retro Desk",
                nameBn = "রেট্রো ডেস্ক",
                descriptionEn = "Nostalgic vintage classroom with wood paneling, chalkboard, and a central heritage oak table.",
                descriptionBn = "সবুজ ব্ল্যাকবোর্ড ও ভিন্টেজ টাইলস ঘেরা ঐতিহ্যবাহী ক্লাসরুমের কেন্দ্রীয় রেট্রো ডেস্ক।",
                rarity = PenRarity.EPIC,
                priceCoins = 1000,
                texturePreset = DeskTexturePreset.LIBRARY_MAHOGANY,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF2D1E12,
                    outerWoodMidHex = 0xFF49311E,
                    surfaceOverlayTopHex = 0x201D130B,
                    surfaceOverlayMidHex = 0x05000000,
                    surfaceOverlayBottomHex = 0x261A1109,
                    borderAccentHex = 0xB3E2B86B,
                    plankTintAlpha = 0.06f,
                    previewBaseHex = 0xFF9C6B3C,
                    previewStripeHex = 0xFF744D28
                )
            ),
            // 11. Rainy Window Desk
            DeskTheme(
                id = RAINY_WINDOW_DESK_ID,
                nameEn = "Rainy Window Desk",
                nameBn = "বৃষ্টিভেজা জানালার ডেস্ক",
                descriptionEn = "Cozy classroom beside rain-streaked glass windows with a central walnut study desk.",
                descriptionBn = "বৃষ্টিভেজা কাচের জানালার পাশে শান্ত ক্লাসরুমের কেন্দ্রীয় ওয়ালনাট ডেস্ক।",
                rarity = PenRarity.EPIC,
                priceCoins = 1100,
                texturePreset = DeskTexturePreset.SCIENCE_LAB_EPOXY,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF1D2833,
                    outerWoodMidHex = 0xFF2D3E4F,
                    surfaceOverlayTopHex = 0x1C14202C,
                    surfaceOverlayMidHex = 0x04000000,
                    surfaceOverlayBottomHex = 0x24131D28,
                    borderAccentHex = 0xA6A5C4E0,
                    plankTintAlpha = 0.05f,
                    previewBaseHex = 0xFF7D5C43,
                    previewStripeHex = 0xFF543D2C
                )
            ),
            // 12. Executive Desk
            DeskTheme(
                id = EXECUTIVE_DESK_ID,
                nameEn = "Executive Desk",
                nameBn = "এক্সিকিউটিভ ডেস্ক",
                descriptionEn = "Refined wood-paneled study room with herringbone floor and a central walnut executive table.",
                descriptionBn = "হেরিংবোন মেঝে ও কাঠের দেয়ালঘেরা অভিজাত স্টাডি রুমের কেন্দ্রীয় ওয়ালনাট ডেস্ক।",
                rarity = PenRarity.LEGENDARY,
                priceCoins = 1800,
                texturePreset = DeskTexturePreset.EXECUTIVE_WALNUT,
                palette = DeskThemePalette(
                    outerWoodDeepHex = 0xFF21140C,
                    outerWoodMidHex = 0xFF3A2315,
                    surfaceOverlayTopHex = 0x1E170D07,
                    surfaceOverlayMidHex = 0x05000000,
                    surfaceOverlayBottomHex = 0x26150B06,
                    borderAccentHex = 0xCCE5BE72,
                    plankTintAlpha = 0.05f,
                    previewBaseHex = 0xFF4F301D,
                    previewStripeHex = 0xFF361F12
                )
            )
        )
    }
}
