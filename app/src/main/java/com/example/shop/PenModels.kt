package com.example.shop

enum class PenRarity {
    COMMON,
    RARE,
    EPIC,
    LEGENDARY
}

enum class PenRarityFilter {
    ALL,
    COMMON,
    RARE,
    EPIC,
    LEGENDARY;

    fun matches(rarity: PenRarity): Boolean = when (this) {
        ALL -> true
        COMMON -> rarity == PenRarity.COMMON
        RARE -> rarity == PenRarity.RARE
        EPIC -> rarity == PenRarity.EPIC
        LEGENDARY -> rarity == PenRarity.LEGENDARY
    }
}

/**
 * Physical real-world stationery construction archetype for each pen.
 * Guarantees 15 genuinely distinct product silhouettes, material finishes,
 * grips, clips, clickers, transparent ink tubes, and nibs.
 */
enum class PenConstructionType {
    TRANSPARENT_HEX_BALLPOINT,
    BLUE_PLASTIC_BALLPOINT,
    SLIM_RED_BALLPOINT,
    RETRACTABLE_CLICK,
    SOFT_GRIP_BALLPOINT,
    SMOOTH_GEL,
    FINE_TIP_ROLLERBALL,
    TRANSPARENT_DEMONSTRATOR_GEL,
    HEAVY_KNURLED_METAL,
    STAINLESS_STEEL_TAPERED,
    EXECUTIVE_LACQUER_ROLLERBALL,
    VINTAGE_RESIN_FOUNTAIN,
    PREMIUM_GOLD_FOUNTAIN,
    CARBON_FIBER,
    LUXURY_BLACK_GOLD
}

/**
 * Configurable collectible stat ratings (0..100) displayed and compared on PenDetailsScreen.
 * Strictly cosmetic — does not alter GamePhysics fairness rules or collision geometry.
 */
data class PenStats(
    val weight: Int,
    val grip: Int,
    val speed: Int,
    val control: Int
)

/**
 * Realistic stationery visual descriptor used across Shop cards, Pen Details,
 * Purchase Confirmation, and ArenaPlayfieldCanvas.
 *
 * When a matching transparent PNG/WebP product render exists in `res/drawable/`
 * under [assetResourceName], the asset loader renders it directly; otherwise the
 * procedural stationery renderer draws the matching [construction] profile.
 */
data class PenAppearance(
    val bodyColorHex: Long,
    val darkColorHex: Long,
    val highlightColorHex: Long,
    val trimColorHex: Long,
    val hasRubberGrip: Boolean = false,
    val isMetallic: Boolean = false,
    val isFountainNib: Boolean = false,
    val construction: PenConstructionType = PenConstructionType.BLUE_PLASTIC_BALLPOINT,
    val inkColorHex: Long = 0xFF1A3A7A,
    val gripColorHex: Long = 0xFF1F2937,
    val assetResourceName: String = ""
)

data class PenItem(
    val id: String,
    val nameEn: String,
    val nameBn: String,
    val descriptionEn: String,
    val descriptionBn: String,
    val materialEn: String,
    val materialBn: String,
    val rarity: PenRarity,
    val priceCoins: Int,
    val stats: PenStats,
    val appearance: PenAppearance,
    val assetFileName: String = "${appearance.assetResourceName}.png"
) {
    val isFree: Boolean
        get() = priceCoins <= 0
}
