package com.example.shop

/**
 * Expanded Phase 9 realistic stationery pen catalog (15 distinct physical pen models).
 *
 * Preserves all 5 original pen IDs (`classic_ball_pen`, `rubber_grip_pen`, `speedy_gel`,
 * `steel_rod`, `golden_fountain`) so existing player collections, equipped state, wallet
 * balances, and Golden Smash eligibility migrate seamlessly without resets.
 */
class PenCatalog(
    val items: List<PenItem> = defaultItems()
) {
    val defaultPenId: String = items.firstOrNull { it.isFree }?.id ?: CLASSIC_BALL_PEN_ID

    fun findById(id: String): PenItem? = items.firstOrNull { it.id == id }

    fun resolveOrDefault(id: String): PenItem = findById(id) ?: items.first()

    fun filterBy(filter: PenRarityFilter): List<PenItem> =
        items.filter { filter.matches(it.rarity) }

    fun validIds(): Set<String> = items.map { it.id }.toSet()

    companion object {
        // Original 5 IDs preserved verbatim for backward-compatible persistence & abilities
        const val CLASSIC_BALL_PEN_ID = "classic_ball_pen"
        const val RUBBER_GRIP_PEN_ID = "rubber_grip_pen"
        const val SPEEDY_GEL_ID = "speedy_gel"
        const val STEEL_ROD_ID = "steel_rod"
        const val GOLDEN_FOUNTAIN_ID = "golden_fountain"

        // 10 new realistic stationery pen IDs (total 15)
        const val BLUE_PLASTIC_BALL_PEN_ID = "blue_plastic_ball_pen"
        const val RED_BALLPOINT_PEN_ID = "red_ballpoint_pen"
        const val RETRACTABLE_CLICK_PEN_ID = "retractable_click_pen"
        const val FINE_TIP_ROLLERBALL_ID = "fine_tip_rollerball"
        const val TRANSPARENT_GEL_PEN_ID = "transparent_gel_pen"
        const val STAINLESS_STEEL_BALLPOINT_ID = "stainless_steel_ballpoint"
        const val EXECUTIVE_ROLLERBALL_ID = "executive_rollerball"
        const val VINTAGE_FOUNTAIN_PEN_ID = "vintage_fountain_pen"
        const val CARBON_FIBER_PEN_ID = "carbon_fiber_pen"
        const val LUXURY_BLACK_GOLD_PEN_ID = "luxury_black_gold_pen"

        fun defaultItems(): List<PenItem> = listOf(
            // =================================================================
            // COMMON (3)
            // =================================================================
            PenItem(
                id = CLASSIC_BALL_PEN_ID,
                nameEn = "Classic Transparent Ballpoint",
                nameBn = "ক্লাসিক স্বচ্ছ বলপয়েন্ট",
                descriptionEn = "Clear hexagonal acrylic barrel with visible blue ink tube and brass tip.",
                descriptionBn = "স্বচ্ছ ষড়ভুজ বডি, ভেতরের নীল কালির নল ও পিতলের নিবযুক্ত ক্লাসিক স্কুল কলম।",
                materialEn = "Clear Polystyrene & Brass Tip",
                materialBn = "স্বচ্ছ পলিস্টাইরিন ও পিতলের টিপ",
                rarity = PenRarity.COMMON,
                priceCoins = 0,
                stats = PenStats(weight = 52, grip = 55, speed = 58, control = 62),
                appearance = PenAppearance(
                    bodyColorHex = 0xFFD9E6F2,
                    darkColorHex = 0xFF1E4E9C,
                    highlightColorHex = 0xFFF7FBFF,
                    trimColorHex = 0xFFD1A04B,
                    construction = PenConstructionType.TRANSPARENT_HEX_BALLPOINT,
                    inkColorHex = 0xFF1D4ED8,
                    assetResourceName = "pen_classic_transparent_ballpoint"
                )
            ),
            PenItem(
                id = BLUE_PLASTIC_BALL_PEN_ID,
                nameEn = "Blue Plastic Ball Pen",
                nameBn = "নীল প্লাস্টিক বল পেন",
                descriptionEn = "Everyday matte-blue molded classroom ballpoint with matching pocket clip.",
                descriptionBn = "প্রতিদিনের ক্লাসরুমের জন্য ম্যাট নীল প্লাস্টিক বডি ও ক্লিপযুক্ত বল পেন।",
                materialEn = "Matte ABS Plastic & Steel Ball",
                materialBn = "ম্যাট এবিএস প্লাস্টিক ও স্টিল বল",
                rarity = PenRarity.COMMON,
                priceCoins = 100,
                stats = PenStats(weight = 50, grip = 58, speed = 62, control = 60),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF2563EB,
                    darkColorHex = 0xFF173E94,
                    highlightColorHex = 0xFF93C5FD,
                    trimColorHex = 0xFFE2E8F0,
                    construction = PenConstructionType.BLUE_PLASTIC_BALLPOINT,
                    inkColorHex = 0xFF1D4ED8,
                    assetResourceName = "pen_blue_plastic_ball_pen"
                )
            ),
            PenItem(
                id = RED_BALLPOINT_PEN_ID,
                nameEn = "Red Ballpoint Pen",
                nameBn = "লাল বলপয়েন্ট পেন",
                descriptionEn = "Slim teacher-desk red ballpoint with white grip collar and tapered chrome cone.",
                descriptionBn = "স্লিম লাল পলিপ্রোপিলিন বডি, সাদা গ্রিপ রিং ও ক্রোম টিপযুক্ত বলপয়েন্ট।",
                materialEn = "Polypropylene & Chrome Cone",
                materialBn = "পলিপ্রোপিলিন ও ক্রোম কোন",
                rarity = PenRarity.COMMON,
                priceCoins = 120,
                stats = PenStats(weight = 48, grip = 60, speed = 65, control = 64),
                appearance = PenAppearance(
                    bodyColorHex = 0xFFC82829,
                    darkColorHex = 0xFF881617,
                    highlightColorHex = 0xFFFCA5A5,
                    trimColorHex = 0xFFF8FAFC,
                    construction = PenConstructionType.SLIM_RED_BALLPOINT,
                    inkColorHex = 0xFFB91C1C,
                    assetResourceName = "pen_red_ballpoint_pen"
                )
            ),

            // =================================================================
            // RARE (5)
            // =================================================================
            PenItem(
                id = RETRACTABLE_CLICK_PEN_ID,
                nameEn = "Retractable Click Pen",
                nameBn = "রিট্র্যাক্টেবল ক্লিক পেন",
                descriptionEn = "Spring-loaded knock-top clicker pen with brushed steel clip and balanced resin body.",
                descriptionBn = "স্প্রিং-চালিত ক্লিক বাটন, স্টিল পকেট ক্লিপ ও সুষম রেজিন বডির আধুনিক কলম।",
                materialEn = "Matte Polycarbonate & Steel Clip",
                materialBn = "ম্যাট পলিকার্বনেট ও স্টিল ক্লিপ",
                rarity = PenRarity.RARE,
                priceCoins = 280,
                stats = PenStats(weight = 56, grip = 74, speed = 68, control = 75),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF334155,
                    darkColorHex = 0xFF1E293B,
                    highlightColorHex = 0xFF94A3B8,
                    trimColorHex = 0xFFE2E8F0,
                    construction = PenConstructionType.RETRACTABLE_CLICK,
                    gripColorHex = 0xFF0F172A,
                    assetResourceName = "pen_retractable_click_pen"
                )
            ),
            PenItem(
                id = RUBBER_GRIP_PEN_ID,
                nameEn = "Soft Grip Ballpoint",
                nameBn = "সফট গ্রিপ বলপয়েন্ট",
                descriptionEn = "Contoured navy stationery barrel wrapped in a textured dimpled silicone grip.",
                descriptionBn = "নরম টেক্সচার্ড সিলিকন রাবার গ্রিপসহ আরামদায়ক নেভি বলপয়েন্ট পেন।",
                materialEn = "ABS Barrel & Silicone Rubber Grip",
                materialBn = "এবিএস বডি ও সিলিকন রাবার গ্রিপ",
                rarity = PenRarity.RARE,
                priceCoins = 300,
                stats = PenStats(weight = 58, grip = 82, speed = 60, control = 78),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF1E5AA8,
                    darkColorHex = 0xFF123669,
                    highlightColorHex = 0xFF93C5FD,
                    trimColorHex = 0xFFDCE4EE,
                    hasRubberGrip = true,
                    construction = PenConstructionType.SOFT_GRIP_BALLPOINT,
                    gripColorHex = 0xFF1F242D,
                    assetResourceName = "pen_soft_grip_ballpoint"
                )
            ),
            PenItem(
                id = SPEEDY_GEL_ID,
                nameEn = "Smooth Gel Pen",
                nameBn = "স্মুথ জেল পেন",
                descriptionEn = "Smoky translucent gel barrel with cushioned finger sleeve and fine needle tip.",
                descriptionBn = "হালকা স্বচ্ছ জেল বডি, কোমল গ্রিপ ও সূক্ষ্ম নিডল টিপযুক্ত জেল পেন।",
                materialEn = "Smoked Acrylic & Soft Elastomer",
                materialBn = "স্মোকড অ্যাক্রিলিক ও নরম ইলাস্টোমার",
                rarity = PenRarity.RARE,
                priceCoins = 350,
                stats = PenStats(weight = 44, grip = 70, speed = 86, control = 74),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF0F766E,
                    darkColorHex = 0xFF0A4A45,
                    highlightColorHex = 0xFF99F6E4,
                    trimColorHex = 0xFFE2E8F0,
                    hasRubberGrip = true,
                    construction = PenConstructionType.SMOOTH_GEL,
                    inkColorHex = 0xFF0D9488,
                    gripColorHex = 0xFF134E4A,
                    assetResourceName = "pen_smooth_gel_pen"
                )
            ),
            PenItem(
                id = FINE_TIP_ROLLERBALL_ID,
                nameEn = "Fine Tip Rollerball",
                nameBn = "ফাইন টিপ রোলারবল",
                descriptionEn = "Precision liquid-ink rollerball featuring an ink viewing window and 0.5mm steel tip.",
                descriptionBn = "কালির মাত্রা দেখার জানালা ও সূক্ষ্ম ০.৫ মিমি স্টিল টিপসহ তরল-কালির রোলারবল।",
                materialEn = "Anodized Matte Polymer & Steel Nib",
                materialBn = "ম্যাট পলিমার ও ০.৫ মিমি স্টিল নিব",
                rarity = PenRarity.RARE,
                priceCoins = 420,
                stats = PenStats(weight = 54, grip = 76, speed = 76, control = 84),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF3F4E5F,
                    darkColorHex = 0xFF232C36,
                    highlightColorHex = 0xFFCBD5E1,
                    trimColorHex = 0xFFC0C9D4,
                    construction = PenConstructionType.FINE_TIP_ROLLERBALL,
                    inkColorHex = 0xFF1D4ED8,
                    assetResourceName = "pen_fine_tip_rollerball"
                )
            ),
            PenItem(
                id = TRANSPARENT_GEL_PEN_ID,
                nameEn = "Transparent Gel Pen",
                nameBn = "স্বচ্ছ জেল পেন",
                descriptionEn = "Crystal-clear demonstrator body showing internal metal spring and smooth gel cartridge.",
                descriptionBn = "সম্পূর্ণ স্বচ্ছ পলিকার্বনেট বডির ভেতরে স্প্রিং ও জেল রিফিল স্পষ্ট দেখা যায়।",
                materialEn = "Crystal Polycarbonate & Steel Spring",
                materialBn = "ক্রিস্টাল পলিকার্বনেট ও স্টিল স্প্রিং",
                rarity = PenRarity.RARE,
                priceCoins = 450,
                stats = PenStats(weight = 46, grip = 72, speed = 82, control = 79),
                appearance = PenAppearance(
                    bodyColorHex = 0xFFE6EEF6,
                    darkColorHex = 0xFF475569,
                    highlightColorHex = 0xFFFFFFFF,
                    trimColorHex = 0xFFCBD5E1,
                    construction = PenConstructionType.TRANSPARENT_DEMONSTRATOR_GEL,
                    inkColorHex = 0xFF1E293B,
                    gripColorHex = 0x99CBD5E1,
                    assetResourceName = "pen_transparent_gel_pen"
                )
            ),

            // =================================================================
            // EPIC (3)
            // =================================================================
            PenItem(
                id = STEEL_ROD_ID,
                nameEn = "Heavy Metal Pen",
                nameBn = "হেভি মেটাল পেন",
                descriptionEn = "Machined gunmetal alloy barrel with diamond-knurled grip and weighted steel knock.",
                descriptionBn = "মেশিনড গানমেটাল অ্যালয় বডি, নার্লড গ্রিপ ও ভারী স্টিল ক্লিকারসহ কলম।",
                materialEn = "Machined Gunmetal Aluminum Alloy",
                materialBn = "মেশিনড গানমেটাল অ্যালুমিনিয়াম অ্যালয়",
                rarity = PenRarity.EPIC,
                priceCoins = 800,
                stats = PenStats(weight = 90, grip = 80, speed = 64, control = 82),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF525B66,
                    darkColorHex = 0xFF2A3038,
                    highlightColorHex = 0xFFD8DFE8,
                    trimColorHex = 0xFFE2E8F0,
                    isMetallic = true,
                    construction = PenConstructionType.HEAVY_KNURLED_METAL,
                    gripColorHex = 0xFF39414A,
                    assetResourceName = "pen_heavy_metal_pen"
                )
            ),
            PenItem(
                id = STAINLESS_STEEL_BALLPOINT_ID,
                nameEn = "Stainless Steel Ballpoint",
                nameBn = "স্টেইনলেস স্টিল বলপয়েন্ট",
                descriptionEn = "Satin-brushed 304 stainless steel tapered barrel with classic chrome arrow clip.",
                descriptionBn = "সাটিন-ব্রাশড ৩০৪ স্টেইনলেস স্টিলের সরু বডি ও ক্রোম পকেট ক্লিপযুক্ত কলম।",
                materialEn = "Brushed 304 Stainless Steel",
                materialBn = "ব্রাশড ৩০৪ স্টেইনলেস স্টিল",
                rarity = PenRarity.EPIC,
                priceCoins = 900,
                stats = PenStats(weight = 82, grip = 74, speed = 74, control = 86),
                appearance = PenAppearance(
                    bodyColorHex = 0xFFB8C0C8,
                    darkColorHex = 0xFF6B747E,
                    highlightColorHex = 0xFFF5F7FA,
                    trimColorHex = 0xFFE5E9EF,
                    isMetallic = true,
                    construction = PenConstructionType.STAINLESS_STEEL_TAPERED,
                    assetResourceName = "pen_stainless_steel_ballpoint"
                )
            ),
            PenItem(
                id = EXECUTIVE_ROLLERBALL_ID,
                nameEn = "Executive Rollerball",
                nameBn = "এক্সিকিউটিভ রোলারবল",
                descriptionEn = "Deep midnight-navy lacquered brass body finished with a satin chrome center band.",
                descriptionBn = "গাঢ় নেভি ল্যাকার পিতলের বডি ও সাটিন ক্রোম সেন্টার ব্যান্ডযুক্ত অফিস রোলারবল।",
                materialEn = "Lacquered Brass & Satin Chrome",
                materialBn = "ল্যাকারড পিতল ও সাটিন ক্রোম",
                rarity = PenRarity.EPIC,
                priceCoins = 1100,
                stats = PenStats(weight = 84, grip = 82, speed = 72, control = 88),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF1B2E4B,
                    darkColorHex = 0xFF0D1726,
                    highlightColorHex = 0xFF7FA3D1,
                    trimColorHex = 0xFFDDE3EC,
                    isMetallic = true,
                    construction = PenConstructionType.EXECUTIVE_LACQUER_ROLLERBALL,
                    assetResourceName = "pen_executive_rollerball"
                )
            ),

            // =================================================================
            // LEGENDARY (4)
            // =================================================================
            PenItem(
                id = VINTAGE_FOUNTAIN_PEN_ID,
                nameEn = "Vintage Fountain Pen",
                nameBn = "ভিন্টেজ ফাউন্টেন পেন",
                descriptionEn = "Heritage burgundy polished resin barrel with antique brass bands and steel-gold nib.",
                descriptionBn = "ঐতিহ্যবাহী বারগান্ডি রেজিন বডি, পিতলের রিং ও ক্লাসিক ফাউন্টেন নিবযুক্ত কলম।",
                materialEn = "Polished Heritage Resin & Brass Trim",
                materialBn = "পলিশড হেরিটেজ রেজিন ও পিতলের ট্রিম",
                rarity = PenRarity.LEGENDARY,
                priceCoins = 1900,
                stats = PenStats(weight = 78, grip = 84, speed = 78, control = 90),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF6B1D2A,
                    darkColorHex = 0xFF3A0D15,
                    highlightColorHex = 0xFFC97B88,
                    trimColorHex = 0xFFD4A44B,
                    isFountainNib = true,
                    construction = PenConstructionType.VINTAGE_RESIN_FOUNTAIN,
                    assetResourceName = "pen_vintage_fountain_pen"
                )
            ),
            PenItem(
                id = CARBON_FIBER_PEN_ID,
                nameEn = "Carbon Fiber Pen",
                nameBn = "কার্বন ফাইবার পেন",
                descriptionEn = "Woven 3K carbon-fiber composite barrel paired with bead-blasted titanium hardware.",
                descriptionBn = "বুননকৃত ৩কে কার্বন ফাইবার বডি ও টাইটানিয়াম ফিনিশ হার্ডওয়্যারের প্রিমিয়াম কলম।",
                materialEn = "3K Woven Carbon Fiber & Titanium",
                materialBn = "৩কে কার্বন ফাইবার ও টাইটানিয়াম",
                rarity = PenRarity.LEGENDARY,
                priceCoins = 2200,
                stats = PenStats(weight = 66, grip = 88, speed = 90, control = 92),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF282C32,
                    darkColorHex = 0xFF14171B,
                    highlightColorHex = 0xFF7B8491,
                    trimColorHex = 0xFFC5CCD4,
                    isMetallic = true,
                    construction = PenConstructionType.CARBON_FIBER,
                    assetResourceName = "pen_carbon_fiber_pen"
                )
            ),
            PenItem(
                id = GOLDEN_FOUNTAIN_ID,
                nameEn = "Premium Gold Fountain Pen",
                nameBn = "প্রিমিয়াম গোল্ড ফাউন্টেন পেন",
                descriptionEn = "Brushed 18k-gold-finish brass body with engraved cap rings and split nib. Unlocks Golden Smash.",
                descriptionBn = "ব্রাশড সোনালি পিতলের বডি ও সূক্ষ্ম ফাউন্টেন নিব। গোল্ডেন স্ম্যাশ দক্ষতা সক্রিয় করে।",
                materialEn = "Gold-Plated Brass & Split Steel Nib",
                materialBn = "গোল্ড-প্লেটেড পিতল ও ফাউন্টেন নিব",
                rarity = PenRarity.LEGENDARY,
                priceCoins = 2500,
                stats = PenStats(weight = 84, grip = 88, speed = 86, control = 95),
                appearance = PenAppearance(
                    bodyColorHex = 0xFFCFA144,
                    darkColorHex = 0xFF785312,
                    highlightColorHex = 0xFFFFF1C1,
                    trimColorHex = 0xFFE4BC63,
                    isMetallic = true,
                    isFountainNib = true,
                    construction = PenConstructionType.PREMIUM_GOLD_FOUNTAIN,
                    assetResourceName = "pen_premium_gold_fountain"
                )
            ),
            PenItem(
                id = LUXURY_BLACK_GOLD_PEN_ID,
                nameEn = "Luxury Black & Gold Pen",
                nameBn = "লাক্সারি ব্ল্যাক অ্যান্ড গোল্ড পেন",
                descriptionEn = "Deep piano-black lacquered brass rollerball accented with refined brushed-gold trim.",
                descriptionBn = "পিয়ানো-ব্ল্যাক ল্যাকারড পিতলের বডি ও পরিমিত ব্রাশড গোল্ড রিংযুক্ত অভিজাত কলম।",
                materialEn = "Piano-Black Lacquered Brass & Gold Trim",
                materialBn = "পিয়ানো-ব্ল্যাক ল্যাকার ও গোল্ড ট্রিম",
                rarity = PenRarity.LEGENDARY,
                priceCoins = 2600,
                stats = PenStats(weight = 86, grip = 86, speed = 84, control = 94),
                appearance = PenAppearance(
                    bodyColorHex = 0xFF1A1C20,
                    darkColorHex = 0xFF0A0B0D,
                    highlightColorHex = 0xFF6B7280,
                    trimColorHex = 0xFFD9AE4C,
                    isMetallic = true,
                    construction = PenConstructionType.LUXURY_BLACK_GOLD,
                    assetResourceName = "pen_luxury_black_gold_pen"
                )
            )
        )
    }
}
