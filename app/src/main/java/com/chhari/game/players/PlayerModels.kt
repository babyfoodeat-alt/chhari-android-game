package com.chhari.game.players

import kotlinx.serialization.Serializable

/**
 * Fixed traditional Chhari player colors and home positions:
 * - Player 1: Yellow (Top)
 * - Player 2: Blue (Left)
 * - Player 3: Green (Right)
 * - Player 4: Red (Bottom)
 */
@Serializable
enum class PlayerColor(
    val defaultOrder: Int,
    val displayKey: String,
    val homeSide: HomeSide,
    val hexPrimary: Long,
    val hexLight: Long,
    val hexDark: Long,
) {
    YELLOW(0, "yellow", HomeSide.TOP, 0xFFF2BE22, 0xFFFFE57F, 0xFF9C7200),
    BLUE(1, "blue", HomeSide.LEFT, 0xFF286FD1, 0xFF79B4FF, 0xFF143E7D),
    GREEN(2, "green", HomeSide.RIGHT, 0xFF279A54, 0xFF74DC9A, 0xFF135C30),
    RED(3, "red", HomeSide.BOTTOM, 0xFFD93B30, 0xFFFF867C, 0xFF8A1812);

    val playerId: String get() = "player_${name.lowercase()}"
}

@Serializable
enum class HomeSide { TOP, LEFT, RIGHT, BOTTOM }

@Serializable
enum class PlayerType { HUMAN, AI }

@Serializable
enum class AiDifficulty { EASY, MEDIUM, HARD }

@Serializable
data class Player(
    val playerId: String,
    val playerName: String,
    val playerColor: PlayerColor,
    val teamId: String? = null,
    val playerType: PlayerType = PlayerType.HUMAN,
    val aiDifficulty: AiDifficulty = AiDifficulty.MEDIUM,
    val isActive: Boolean = true,
)

@Serializable
data class PlayerRuntimeState(
    val playerId: String,
    val innerRouteUnlocked: Boolean = false,
    val capturesMade: Int = 0,
    val gotiyanLost: Int = 0,
    val totalPointsRolled: Int = 0,
    val totalThrows: Int = 0,
    val totalChariRolled: Int = 0,
    val totalEightsRolled: Int = 0,
)
