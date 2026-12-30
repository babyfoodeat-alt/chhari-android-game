package com.chhari.game.board

import com.chhari.game.players.PlayerColor
import kotlinx.serialization.Serializable

@Serializable
enum class NodeType {
    /** Waiting slot inside a player's outer Home yard (before entering play). */
    HOME_YARD,

    /** Outer square route playable node. */
    OUTER,

    /** Player's own X-marked Home safe square on the outer route (entry & Pakki point). */
    HOME_SAFE,

    /** Player-exclusive inner route square leading to the central Winning Box. */
    INNER,

    /** Central Winning Box (final destination for all players). */
    WINNING_BOX,
}

@Serializable
data class BoardNode(
    val nodeId: String,
    val nodeType: NodeType,
    /** Normalized grid column (0..gridSize-1) for responsive board rendering. */
    val xCoordinate: Float,
    /** Normalized grid row (0..gridSize-1) for responsive board rendering. */
    val yCoordinate: Float,
    val isSafe: Boolean = false,
    /** Non-null for HOME_SAFE, HOME_YARD, and player-exclusive INNER nodes. */
    val ownerPlayerId: String? = null,
    /** Next node along the outer loop (or inner route / winning box) per player. */
    val nextNodeByPlayer: Map<String, String> = emptyMap(),
    /** Optional inner-route entry branch when a PAKKI goti leaves its HOME_SAFE square. */
    val innerEntryNodeId: String? = null,
    val isInnerRoute: Boolean = false,
    val isWinningBox: Boolean = false,
    /** Visual indicator for X-marked safe squares. */
    val hasXMark: Boolean = false,
)
