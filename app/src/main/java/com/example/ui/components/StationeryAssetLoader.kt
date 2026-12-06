package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import com.example.R
import com.example.shop.DeskTexturePreset
import com.example.shop.DeskTheme
import com.example.shop.PenAppearance
import com.example.shop.PenCatalog

/**
 * Resolution downsampling tiers tailored to each surface so Shop scrolling and Arena physics
 * stay memory-lean while Pen Details showcases full commercial product crispness.
 */
enum class PenAssetRenderTier(val targetWidthPx: Int) {
    /** Two-column Shop grid cards & Purchase Confirmation dialog. */
    SHOP_CARD(targetWidthPx = 420),

    /** Real-time 60fps Arena gameplay & collisions. */
    ARENA_GAMEPLAY(targetWidthPx = 384),

    /** Large hero product showcase on PenDetailsScreen. */
    PEN_DETAILS(targetWidthPx = 960)
}

/**
 * Pure-Kotlin, thread-safe, memory-bounded LRU cache enforcing a hard byte ceiling.
 * Shared by [StationeryAssetLoader] at runtime and verified directly in JVM unit tests.
 */
class BoundedAssetCache<V : Any>(
    val maxBytes: Int
) {
    private data class Entry<V>(val value: V, val sizeBytes: Int)

    private val map = LinkedHashMap<String, Entry<V>>(16, 0.75f, true)
    private var currentBytesInternal: Int = 0
    private var hitsInternal: Int = 0
    private var missesInternal: Int = 0

    @Synchronized
    fun get(key: String): V? {
        val entry = map[key]
        return if (entry != null) {
            hitsInternal++
            entry.value
        } else {
            missesInternal++
            null
        }
    }

    @Synchronized
    fun put(key: String, value: V, sizeBytes: Int): Boolean {
        val safeBytes = sizeBytes.coerceAtLeast(1)
        if (safeBytes > maxBytes) {
            return false
        }
        map.remove(key)?.let { previous ->
            currentBytesInternal -= previous.sizeBytes
        }
        map[key] = Entry(value, safeBytes)
        currentBytesInternal += safeBytes
        trimToSize()
        return true
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun currentBytes(): Int = currentBytesInternal

    @Synchronized
    fun hitCount(): Int = hitsInternal

    @Synchronized
    fun missCount(): Int = missesInternal

    @Synchronized
    fun containsKey(key: String): Boolean = map.containsKey(key)

    @Synchronized
    fun clear() {
        map.clear()
        currentBytesInternal = 0
    }

    private fun trimToSize() {
        val iterator = map.entries.iterator()
        while (currentBytesInternal > maxBytes && iterator.hasNext()) {
            val eldest = iterator.next()
            currentBytesInternal -= eldest.value.sizeBytes
            iterator.remove()
        }
    }
}

/**
 * Memory-bounded, lazy-loading asset resolver for photorealistic transparent pen product
 * renders (PNG & WebP in `res/drawable/`) and bundled photographic desk textures.
 *
 * Performance & safety guarantees:
 * - Hard 4 MB RGBA bitmap cache ceiling (`BoundedAssetCache`) prevents OOM & leaks.
 * - Tier-aware downsampling (`SHOP_CARD`, `ARENA_GAMEPLAY`, `PEN_DETAILS`) avoids repeated
 *   full-resolution decoding during Shop scrolling or rapid Arena collisions.
 * - Compile-time `R.drawable.*` lookup for all 15 bundled pen assets (R8/ProGuard safe) plus
 *   dynamic resource lookup for drop-in PNG/WebP extensions.
 * - Gracefully returns `null` on missing, unreadable, or corrupt assets so `drawCatalogPen`
 *   falls back to the realistic Canvas renderer without crashing.
 */
object StationeryAssetLoader {
    /** 4 MB hard memory ceiling for cached RGBA pen bitmaps across all tiers. */
    const val MAX_PEN_CACHE_BYTES: Int = 4 * 1024 * 1024

    /**
     * Ratio of actual pen length (880px) to uniform transparent PNG canvas width (960px).
     * Used by `drawCatalogPen` so the photorealistic pen's tip-to-tail visual length aligns
     * 1:1 with `PenState.length` without altering collision geometry.
     */
    const val NORMALIZED_PEN_HORIZONTAL_FILL: Float = 880f / 960f

    private val penBitmapCache = BoundedAssetCache<ImageBitmap>(maxBytes = MAX_PEN_CACHE_BYTES)

    /**
     * Compile-time drawable mapping for all 15 bundled transparent PNG pen renders.
     * Guarantees zero reflection overhead and full ProGuard/R8 resource retention.
     */
    @DrawableRes
    fun bundledPenDrawableResId(assetResourceName: String): Int = when (assetResourceName) {
        "pen_classic_transparent_ballpoint" -> R.drawable.pen_classic_transparent_ballpoint
        "pen_blue_plastic_ball_pen" -> R.drawable.pen_blue_plastic_ball_pen
        "pen_red_ballpoint_pen" -> R.drawable.pen_red_ballpoint_pen
        "pen_retractable_click_pen" -> R.drawable.pen_retractable_click_pen
        "pen_soft_grip_ballpoint" -> R.drawable.pen_soft_grip_ballpoint
        "pen_smooth_gel_pen" -> R.drawable.pen_smooth_gel_pen
        "pen_fine_tip_rollerball" -> R.drawable.pen_fine_tip_rollerball
        "pen_transparent_gel_pen" -> R.drawable.pen_transparent_gel_pen
        "pen_heavy_metal_pen" -> R.drawable.pen_heavy_metal_pen
        "pen_stainless_steel_ballpoint" -> R.drawable.pen_stainless_steel_ballpoint
        "pen_executive_rollerball" -> R.drawable.pen_executive_rollerball
        "pen_vintage_fountain_pen" -> R.drawable.pen_vintage_fountain_pen
        "pen_carbon_fiber_pen" -> R.drawable.pen_carbon_fiber_pen
        "pen_premium_gold_fountain" -> R.drawable.pen_premium_gold_fountain
        "pen_luxury_black_gold_pen" -> R.drawable.pen_luxury_black_gold_pen
        else -> 0
    }

    /**
     * Loads and caches a transparent PNG or WebP pen product render for the requested [tier].
     * Returns `null` if the asset is missing or invalid so Canvas fallback renders safely.
     */
    fun loadPenProductBitmap(
        context: Context,
        assetResourceName: String,
        tier: PenAssetRenderTier = PenAssetRenderTier.SHOP_CARD
    ): ImageBitmap? {
        val sanitizedName = sanitizeResourceName(assetResourceName) ?: return null
        val cacheKey = "${sanitizedName}_${tier.name}"

        penBitmapCache.get(cacheKey)?.let { return it }

        val resId = resolvePenDrawableResId(context, sanitizedName)
        if (resId == 0) return null

        val decoded = safeDecodeBitmap(
            decoder = {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                    return@safeDecodeBitmap null
                }

                val sampleSize = computeInSampleSize(bounds.outWidth, tier.targetWidthPx)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                val bitmap = BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
                    ?: return@safeDecodeBitmap null
                if (bitmap.width <= 0 || bitmap.height <= 0) {
                    bitmap.recycle()
                    return@safeDecodeBitmap null
                }
                bitmap.asImageBitmap()
            }
        ) ?: return null

        val approxBytes = estimateRgbaBytes(decoded.width, decoded.height)
        penBitmapCache.put(cacheKey, decoded, approxBytes)
        return decoded
    }

    /**
     * Resolves a pen drawable by compile-time ID first, then falls back to `Resources.getIdentifier`
     * so custom drop-in `.png` or `.webp` resources are discovered automatically.
     */
    @DrawableRes
    fun resolvePenDrawableResId(context: Context, assetResourceName: String): Int {
        val sanitized = sanitizeResourceName(assetResourceName) ?: return 0
        val bundled = bundledPenDrawableResId(sanitized)
        if (bundled != 0) return bundled
        return runCatching {
            context.resources.getIdentifier(sanitized, "drawable", context.packageName)
        }.getOrDefault(0)
    }

    /**
     * Compile-time drawable mapping for all 12 redesigned photorealistic classroom & room
     * environment themes (each featuring its own surrounding environment and central table).
     * Guarantees zero reflection overhead and full ProGuard/R8 resource retention.
     */
    @DrawableRes
    fun bundledThemeDrawableResId(themeId: String): Int = when (themeId) {
        com.example.shop.ThemeCatalog.CLASSROOM_DESK_ID -> R.drawable.img_desk_classroom_desk
        com.example.shop.ThemeCatalog.OLD_WOODEN_DESK_ID -> R.drawable.img_desk_old_wooden_desk
        com.example.shop.ThemeCatalog.MODERN_CLASSROOM_ID -> R.drawable.img_desk_modern_classroom
        com.example.shop.ThemeCatalog.LIBRARY_DESK_ID -> R.drawable.img_desk_library_desk
        com.example.shop.ThemeCatalog.SCIENCE_LABORATORY_ID -> R.drawable.img_desk_science_laboratory
        com.example.shop.ThemeCatalog.ART_STUDIO_ID -> R.drawable.img_desk_art_studio
        com.example.shop.ThemeCatalog.EXAMINATION_HALL_ID -> R.drawable.img_desk_examination_hall
        com.example.shop.ThemeCatalog.CANTEEN_DESK_ID -> R.drawable.img_desk_canteen_desk
        com.example.shop.ThemeCatalog.MODERN_OFFICE_DESK_ID -> R.drawable.img_desk_modern_office_desk
        com.example.shop.ThemeCatalog.RETRO_DESK_ID -> R.drawable.img_desk_retro_desk
        com.example.shop.ThemeCatalog.RAINY_WINDOW_DESK_ID -> R.drawable.img_desk_rainy_window_desk
        com.example.shop.ThemeCatalog.EXECUTIVE_DESK_ID -> R.drawable.img_desk_executive_desk
        else -> 0
    }

    /**
     * Resolves the photographic classroom-and-table drawable for any [DeskTheme].
     * Prefers the compile-time per-theme drawable first so every theme displays its own
     * unique photorealistic environment without R8/ProGuard resource stripping.
     */
    @DrawableRes
    fun resolveDeskThemeDrawableResId(context: Context, theme: DeskTheme): Int {
        val bundled = bundledThemeDrawableResId(theme.id)
        if (bundled != 0) return bundled

        val customName = sanitizeResourceName(theme.preferredAssetName)
        if (customName != null) {
            val customResId = runCatching {
                context.resources.getIdentifier(customName, "drawable", context.packageName)
            }.getOrDefault(0)
            if (customResId != 0) return customResId
        }
        return presetDrawableResId(theme.texturePreset)
    }

    @DrawableRes
    fun presetDrawableResId(preset: DeskTexturePreset): Int = when (preset) {
        DeskTexturePreset.CLASSIC_CLASSROOM_WOOD -> R.drawable.img_desk_classroom_desk
        DeskTexturePreset.LIBRARY_MAHOGANY -> R.drawable.img_desk_library_desk
        DeskTexturePreset.MODERN_OFFICE_OAK -> R.drawable.img_desk_modern_office_desk
        DeskTexturePreset.SCIENCE_LAB_EPOXY -> R.drawable.img_desk_science_laboratory
        DeskTexturePreset.EXECUTIVE_WALNUT -> R.drawable.img_desk_executive_desk
        DeskTexturePreset.ART_STUDIO_BIRCH -> R.drawable.img_desk_art_studio
    }

    /**
     * Returns all expected pen product render filenames that are not currently bundled.
     */
    fun missingPenProductAssetNames(
        context: Context,
        catalog: PenCatalog = PenCatalog()
    ): List<String> = catalog.items.mapNotNull { pen ->
        val name = pen.appearance.assetResourceName
        if (resolvePenDrawableResId(context, name) == 0) pen.assetFileName else null
    }

    fun clearPenCache() {
        penBitmapCache.clear()
    }

    fun cachedPenBytes(): Int = penBitmapCache.currentBytes()

    fun cachedPenCount(): Int = penBitmapCache.size()

    internal fun sanitizeResourceName(raw: String): String? {
        val trimmed = raw.trim()
            .removeSuffix(".png")
            .removeSuffix(".webp")
            .removeSuffix(".PNG")
            .removeSuffix(".WEBP")
        if (trimmed.isEmpty()) return null
        if (!trimmed.all { it.isLowerCase() || it.isDigit() || it == '_' }) return null
        return trimmed
    }

    internal fun computeInSampleSize(sourceWidth: Int, targetWidth: Int): Int {
        if (sourceWidth <= 0 || targetWidth <= 0) return 1
        var sample = 1
        while (sourceWidth / (sample * 2) >= targetWidth) {
            sample *= 2
        }
        return sample
    }

    internal fun computeInSampleSizeForTier(sourceWidth: Int, tier: PenAssetRenderTier): Int =
        computeInSampleSize(sourceWidth, tier.targetWidthPx)

    internal fun estimateRgbaBytes(widthPx: Int, heightPx: Int): Int {
        if (widthPx <= 0 || heightPx <= 0) return 0
        val bytes = widthPx.toLong() * heightPx.toLong() * 4L
        return bytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    internal fun <T> safeDecodeBitmap(decoder: () -> T?): T? = try {
        decoder()
    } catch (_: OutOfMemoryError) {
        penBitmapCache.clear()
        null
    } catch (_: Throwable) {
        null
    }
}

@Composable
fun rememberPenProductBitmap(
    appearance: PenAppearance,
    tier: PenAssetRenderTier = PenAssetRenderTier.SHOP_CARD
): ImageBitmap? {
    val context = LocalContext.current
    return remember(appearance.assetResourceName, tier) {
        StationeryAssetLoader.loadPenProductBitmap(
            context = context,
            assetResourceName = appearance.assetResourceName,
            tier = tier
        )
    }
}

@Composable
@DrawableRes
fun rememberDeskThemeDrawableResId(theme: DeskTheme): Int {
    val context = LocalContext.current
    return remember(theme.id, theme.preferredAssetName, theme.texturePreset) {
        StationeryAssetLoader.resolveDeskThemeDrawableResId(context, theme)
    }
}
