package com.example.domain.engine

import androidx.compose.ui.graphics.Color

object GameConstants {
    const val BOTTLE_CAPACITY = 5
    const val MIN_COLORS = 8
    const val MAX_COLORS = 8
    const val FIXED_EMPTY_BOTTLES = 3
    const val MIN_TOTAL_BOTTLES = 11
    const val MAX_BASE_BOTTLES = 11
    const val MAX_EXTRA_TUBES = 2
    const val MAX_TOTAL_BOTTLES = MAX_BASE_BOTTLES + MAX_EXTRA_TUBES
    const val TOTAL_LEVELS = 5500
    const val MAX_HISTORY_MOVES = 120
    const val DEFAULT_UNDOS = 5
    const val DEFAULT_HINTS = 5
    const val DEFAULT_SKIPS = 3
    const val DEFAULT_FAUCETS = 3
    const val MAX_BOOSTER_CAP = 99
    val MILESTONE_LEVELS = setOf(100, 450, 1200, 2400, 3800, 5500)
}

enum class LiquidPattern {
    WAVES, DIAGONAL, DOTS, STRIPES, GRID, CHEVRON, PLUS, RING, TRIANGLE, DIAMOND, CROSS, BARS
}

enum class LiquidColor(
    val id: String,
    val displayName: String,
    val hex: Color,
    val lightHex: Color,
    val deepHex: Color,
    val symbol: String,
    val pattern: LiquidPattern,
    val textOnColor: Color
) {
    BLUE("blue", "Blue", Color(0xFF2176F3), Color(0xFF64AAFF), Color(0xFF104EB0), "●", LiquidPattern.WAVES, Color(0xFFFFFFFF)),
    RED("red", "Red", Color(0xFFEA3535), Color(0xFFFF7070), Color(0xFFB01919), "▲", LiquidPattern.DIAGONAL, Color(0xFFFFFFFF)),
    EMERALD_GREEN("emerald", "Emerald Green", Color(0xFF12B76A), Color(0xFF55DC9C), Color(0xFF0A7D47), "◆", LiquidPattern.DOTS, Color(0xFFFFFFFF)),
    YELLOW("yellow", "Yellow", Color(0xFFF5C91A), Color(0xFFFFE15F), Color(0xFFC29500), "★", LiquidPattern.STRIPES, Color(0xFF231C04)),
    PURPLE("purple", "Purple", Color(0xFF8B47E6), Color(0xFFB582F7), Color(0xFF5B22AD), "■", LiquidPattern.GRID, Color(0xFFFFFFFF)),
    BROWN("brown", "Brown", Color(0xFF9B5A2E), Color(0xFFC4875D), Color(0xFF693514), "≡", LiquidPattern.BARS, Color(0xFFFFFFFF)),
    ORANGE("orange", "Orange", Color(0xFFFF7D1A), Color(0xFFFFAA66), Color(0xFFC45200), "✚", LiquidPattern.PLUS, Color(0xFF2B1402)),
    PINK("pink", "Pink", Color(0xFFEB4E9B), Color(0xFFFF8BC5), Color(0xFFB3256B), "♥", LiquidPattern.RING, Color(0xFFFFFFFF));

    companion object {
        val ORDER: List<LiquidColor> = entries
        fun byIndex(index: Int): LiquidColor = ORDER[index.coerceIn(0, ORDER.lastIndex)]
        fun indexById(id: String): Int = ORDER.indexOfFirst { it.id == id }.coerceAtLeast(0)
    }
}

enum class DifficultyTier(
    val id: String,
    val label: String,
    val minLevel: Int,
    val maxLevel: Int,
    val showSubtitleInHud: Boolean,
    val minTransPerColor: Double,
    val maxNodes: Int,
    val bossCadence: Int
) {
    BEGINNER("beginner", "Hard Start", 1, 10, false, 2.85, 4500, 10),
    EASY("easy", "Tactical", 11, 30, false, 2.85, 5000, 10),
    INTERMEDIATE("intermediate", "Brutal", 31, 60, false, 2.88, 5500, 10),
    HARD("hard", "Hard", 61, 450, true, 2.88, 6000, 25),
    VERY_HARD("very-hard", "Very Hard", 451, 1200, true, 2.90, 6500, 25),
    EXPERT("expert", "Expert", 1201, 2400, true, 2.90, 7000, 25),
    MASTER("master", "Master", 2401, 3800, true, 2.92, 7500, 20),
    INSANE("insane", "Insane", 3801, Int.MAX_VALUE, true, 2.92, 8000, 20);
}

data class PourMove(
    val from: Int,
    val to: Int,
    val color: Int = -1,
    val amount: Int = 0
)

data class LevelData(
    val id: String,
    val levelNumber: Int,
    val isDaily: Boolean = false,
    val colorCount: Int,
    val capacity: Int = GameConstants.BOTTLE_CAPACITY,
    val bottles: List<List<Int>>,
    val moveTarget: Int,
    val solution: List<PourMove>,
    val tier: DifficultyTier,
    val isBoss: Boolean,
    val isMilestone: Boolean,
    val seed: String
)

sealed interface HintResult {
    data class Move(val from: Int, val to: Int) : HintResult
    data object DeadEnd : HintResult
}

enum class ThemeMode(val id: String, val label: String) {
    DARK("dark", "Dark"),
    LIGHT("light", "Light"),
    SYSTEM("system", "System");
    companion object {
        fun fromId(id: String): ThemeMode = entries.find { it.id == id } ?: DARK
    }
}

enum class BackdropStyle(val id: String, val label: String) {
    GRID("grid", "Gradient Grid"),
    FLASKS("flasks", "Flask Pattern");
    companion object {
        fun fromId(id: String): BackdropStyle = entries.find { it.id == id } ?: GRID
    }
}

data class LiquidSwatch(
    val hex: Color,
    val lightHex: Color,
    val deepHex: Color,
    val textOnColor: Color
)

enum class LiquidPalette(
    val id: String,
    val label: String,
    val subtitle: String,
    val swatches: List<LiquidSwatch>
) {
    CLASSIC(
        id = "classic",
        label = "Classic",
        subtitle = "Crisp & vibrant",
        swatches = LiquidColor.ORDER.map {
            LiquidSwatch(it.hex, it.lightHex, it.deepHex, it.textOnColor)
        }
    ),
    MACARON(
        id = "macaron",
        label = "Macaron",
        subtitle = "Soft candy pastels",
        swatches = listOf(
            LiquidSwatch(Color(0xFF5FA8FF), Color(0xFF9AC9FF), Color(0xFF2F72C4), Color(0xFF0A2444)), // Blue
            LiquidSwatch(Color(0xFFFF7A8A), Color(0xFFFFB0BA), Color(0xFFC94456), Color(0xFF3E0B14)), // Coral Red
            LiquidSwatch(Color(0xFF5CD9A8), Color(0xFF9EF0CF), Color(0xFF2A9B70), Color(0xFF063121)), // Mint Green
            LiquidSwatch(Color(0xFFFFDF6B), Color(0xFFFFEEAD), Color(0xFFC7A428), Color(0xFF382B03)), // Butter Yellow
            LiquidSwatch(Color(0xFFB388FF), Color(0xFFD5BEFF), Color(0xFF7B4EC9), Color(0xFF1F0942)), // Lavender
            LiquidSwatch(Color(0xFFC49272), Color(0xFFDFBBA2), Color(0xFF8C5B3B), Color(0xFF2D1608)), // Cocoa Latte
            LiquidSwatch(Color(0xFFFFA96E), Color(0xFFFFCEA8), Color(0xFFC86F33), Color(0xFF391904)), // Peach
            LiquidSwatch(Color(0xFFFF9BD5), Color(0xFFFFC8E8), Color(0xFFC65E9B), Color(0xFF3E0B2B))  // Cotton Pink
        )
    ),
    NEON(
        id = "neon",
        label = "Neon Glow",
        subtitle = "Electric arcade pop",
        swatches = listOf(
            LiquidSwatch(Color(0xFF00D4FF), Color(0xFF7AEBFF), Color(0xFF0088B3), Color(0xFF002430)), // Electric Cyan
            LiquidSwatch(Color(0xFFFF2E63), Color(0xFFFF7D9E), Color(0xFFB80E3B), Color(0xFFFFFFFF)), // Laser Crimson
            LiquidSwatch(Color(0xFF39FF88), Color(0xFF8FFFC0), Color(0xFF0EA84D), Color(0xFF032E15)), // Acid Mint
            LiquidSwatch(Color(0xFFFFEE32), Color(0xFFFFF68F), Color(0xFFBFA800), Color(0xFF2E2700)), // Volt Yellow
            LiquidSwatch(Color(0xFFA83BFF), Color(0xFFD194FF), Color(0xFF6B10B8), Color(0xFFFFFFFF)), // Ultraviolet
            LiquidSwatch(Color(0xFFAA6C39), Color(0xFFD49D6A), Color(0xFF6E3D14), Color(0xFFFFFFFF)), // Electric Bronze
            LiquidSwatch(Color(0xFFFF7A00), Color(0xFFFFB266), Color(0xFFB84E00), Color(0xFF2D1200)), // Solar Orange
            LiquidSwatch(Color(0xFFFF4FD8), Color(0xFFFF9BEA), Color(0xFFB81A95), Color(0xFFFFFFFF))  // Hyper Pink
        )
    ),
    JEWEL(
        id = "jewel",
        label = "Jewel Reef",
        subtitle = "Deep ocean gems",
        swatches = listOf(
            LiquidSwatch(Color(0xFF1A62C4), Color(0xFF5394EB), Color(0xFF0B3B80), Color(0xFFFFFFFF)), // Sapphire
            LiquidSwatch(Color(0xFFC42847), Color(0xFFEB607C), Color(0xFF801028), Color(0xFFFFFFFF)), // Ruby
            LiquidSwatch(Color(0xFF0E9F8B), Color(0xFF49CEBC), Color(0xFF066356), Color(0xFFFFFFFF)), // Sea Emerald
            LiquidSwatch(Color(0xFFE0A81C), Color(0xFFF5CA5B), Color(0xFF9C6F04), Color(0xFF2A1D00)), // Citrine
            LiquidSwatch(Color(0xFF6D3FB8), Color(0xFF9B71DF), Color(0xFF421F7B), Color(0xFFFFFFFF)), // Amethyst
            LiquidSwatch(Color(0xFF7D4B32), Color(0xFFAD7B62), Color(0xFF4C2816), Color(0xFFFFFFFF)), // Espresso
            LiquidSwatch(Color(0xFFD96429), Color(0xFFF09362), Color(0xFF94390C), Color(0xFFFFFFFF)), // Jasper
            LiquidSwatch(Color(0xFFBD3B82), Color(0xFFE374B1), Color(0xFF7D1B51), Color(0xFFFFFFFF))  // Tourmaline
        )
    ),
    ORCHARD(
        id = "orchard",
        label = "Autumn",
        subtitle = "Warm earthy tones",
        swatches = listOf(
            LiquidSwatch(Color(0xFF4B7FA3), Color(0xFF7FB0D1), Color(0xFF2A526E), Color(0xFFFFFFFF)), // Slate Blue
            LiquidSwatch(Color(0xFFC44536), Color(0xFFE6776A), Color(0xFF852217), Color(0xFFFFFFFF)), // Crimson Berry
            LiquidSwatch(Color(0xFF5D9B64), Color(0xFF8FC795), Color(0xFF36693B), Color(0xFFFFFFFF)), // Sage Moss
            LiquidSwatch(Color(0xFFDFB03A), Color(0xFFF2D074), Color(0xFFA07914), Color(0xFF2C2002)), // Honey Mustard
            LiquidSwatch(Color(0xFF7E5282), Color(0xFFA97DAE), Color(0xFF4E2D52), Color(0xFFFFFFFF)), // Plum Fig
            LiquidSwatch(Color(0xFF8E5B3A), Color(0xFFBA8968), Color(0xFF5A331A), Color(0xFFFFFFFF)), // Chestnut
            LiquidSwatch(Color(0xFFE07A3B), Color(0xFFF2A777), Color(0xFFA14B17), Color(0xFF2D1202)), // Terracotta
            LiquidSwatch(Color(0xFFD67391), Color(0xFFEDABC0), Color(0xFF99425D), Color(0xFFFFFFFF))  // Dusty Rose
        )
    );

    fun swatch(colorIndex: Int): LiquidSwatch = swatches[colorIndex.coerceIn(0, swatches.lastIndex)]

    companion object {
        fun fromId(id: String): LiquidPalette = entries.find { it.id == id } ?: CLASSIC
    }
}

enum class TubeSkin(val id: String, val label: String) {
    CLASSIC("classic", "Lab Glass"),
    FROST("frost", "Sea Frost"),
    CRYSTAL("crystal", "Prism Gold"),
    OBSIDIAN("obsidian", "Obsidian"),
    AURORA("aurora", "Rose Copper");
    companion object {
        fun fromId(id: String): TubeSkin = entries.find { it.id == id } ?: CLASSIC
    }
}

enum class PlayerAvatar(
    val id: String,
    val label: String,
    val gradientStart: Color,
    val gradientMid: Color,
    val gradientEnd: Color
) {
    COBALT_DROP("cobalt-drop", "Cobalt Drop", Color(0xFF6EA8FF), Color(0xFF3E63F5), Color(0xFF23339B)),
    CORAL_FLASK("coral-flask", "Coral Flask", Color(0xFFFF9E88), Color(0xFFF15B4C), Color(0xFFB52B34)),
    EMERALD_POTION("emerald-potion", "Emerald Vial", Color(0xFF67F0C4), Color(0xFF1DBB89), Color(0xFF0E6E58)),
    AMBER_SPARK("amber-spark", "Amber Spark", Color(0xFFFFE07A), Color(0xFFF4A825), Color(0xFFBD630D)),
    VIOLET_MIST("violet-mist", "Violet Mist", Color(0xFFC7A4FF), Color(0xFF7C5CF6), Color(0xFF4829A8)),
    AQUA_PRISM("aqua-prism", "Aqua Prism", Color(0xFF7FF4FF), Color(0xFF24B8D4), Color(0xFF0E678A)),
    RUBY_FLAME("ruby-flame", "Ruby Pour", Color(0xFFFF8FB8), Color(0xFFE03F7D), Color(0xFF8F1B4A)),
    MINT_LEAF("mint-leaf", "Lime Dew", Color(0xFFC6F77B), Color(0xFF65C430), Color(0xFF2F7A1C)),
    INDIGO_MOON("indigo-moon", "Indigo Moon", Color(0xFF98A5FF), Color(0xFF525BE6), Color(0xFF242670)),
    SUNSET_WAVE("sunset-wave", "Sunset Wave", Color(0xFFFFB56B), Color(0xFFF26B5B), Color(0xFF9A37B5)),
    PRISM_STAR("prism-star", "Prism Star", Color(0xFF8EF1F9), Color(0xFF7C73FF), Color(0xFFE25EC6)),
    CRYSTAL_CROWN("crystal-crown", "Master Crown", Color(0xFFFFF0A8), Color(0xFFE8B130), Color(0xFF9E5E10));

    companion object {
        val DEFAULT = COBALT_DROP
        fun fromId(id: String): PlayerAvatar = entries.find { it.id == id } ?: DEFAULT
    }
}

data class GameSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val backdropStyle: BackdropStyle = BackdropStyle.GRID,
    val tubeSkin: TubeSkin = TubeSkin.CLASSIC,
    val liquidPalette: LiquidPalette = LiquidPalette.CLASSIC,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val relaxMode: Boolean = false,
    val colorblindMode: Boolean = false,
    val reducedMotion: Boolean = false,
    val showMoveCount: Boolean = true
)

data class PlayerProfile(
    val username: String = "Guest",
    val avatarId: String = PlayerAvatar.DEFAULT.id,
    val isSignedIn: Boolean = false,
    val email: String? = null,
    val serverUrl: String = ""
)

data class LevelRecord(
    val levelNumber: Int,
    val bestMoves: Int,
    val moveTarget: Int,
    val stars: Int,
    val completedAt: String
)

data class DailyRecord(
    val dateKey: String,
    val moves: Int,
    val moveTarget: Int,
    val completedAt: String
)

data class ActiveBoardSnapshot(
    val levelId: String,
    val levelNumber: Int,
    val initialBottles: List<List<Int>>,
    val bottles: List<List<Int>>,
    val history: List<PourMove>,
    val moves: Int,
    val extraTubesUsed: Int,
    val savedAt: String
)

data class PlayerProgress(
    val currentLevel: Int = 1,
    val highestUnlocked: Int = 1,
    val totalCompleted: Int = 0,
    val totalHintsUsed: Int = 0,
    val totalUndosUsed: Int = 0,
    val undosRemaining: Int = GameConstants.DEFAULT_UNDOS,
    val hintsRemaining: Int = GameConstants.DEFAULT_HINTS,
    val skipsRemaining: Int = GameConstants.DEFAULT_SKIPS,
    val faucetsRemaining: Int = GameConstants.DEFAULT_FAUCETS,
    val dailyStreak: Int = 0,
    val lastDailyDate: String? = null,
    val levels: Map<Int, LevelRecord> = emptyMap(),
    val dailyHistory: Map<String, DailyRecord> = emptyMap(),
    val activeBoard: ActiveBoardSnapshot? = null
)
