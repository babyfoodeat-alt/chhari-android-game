package com.chhari.game.board

import com.chhari.game.players.PlayerColor

/**
 * Editable, configurable board route definition for Chhari.
 *
 * NOTE ABOUT REFERENCE IMAGES:
 * The two visual board reference images described in the specification were not
 * attached in the build workspace. To avoid silently hardcoding assumptions inside
 * the engine or UI, ALL board geometry, outer loop order, X-marked safe squares,
 * inner-route nodes, and winning-box links are centralized here.
 *
 * Default layout: Classic 7x7 Traditional Punjabi Chhari square board
 * - Grid coordinates: col 0..6, row 0..6 (origin at top-left)
 * - Outer square route: 24 playable squares around the perimeter
 *   * Default direction: COUNTER_CLOCKWISE (configurable below)
 *   * Player 1 (Yellow, Top):    HOME_SAFE at (3, 0)
 *   * Player 2 (Blue, Left):     HOME_SAFE at (0, 3)
 *   * Player 3 (Green, Right):   HOME_SAFE at (6, 3)
 *   * Player 4 (Red, Bottom):    HOME_SAFE at (3, 6)
 * - X-marked safe squares (8 outer):
 *   * All 4 HOME_SAFE squares: (3,0), (0,3), (6,3), (3,6)
 *   * All 4 outer corner safe squares: (0,0), (0,6), (6,6), (6,0)
 * - Player-exclusive inner routes (each player enters ONLY their own color lane):
 *   * Yellow: (3,0) -> (3,1) -> (3,2) -> CENTER_WIN (3,3)
 *   * Blue:   (0,3) -> (1,3) -> (2,3) -> CENTER_WIN (3,3)
 *   * Green:  (6,3) -> (5,3) -> (4,3) -> CENTER_WIN (3,3)
 *   * Red:    (3,6) -> (3,5) -> (3,4) -> CENTER_WIN (3,3)
 * - Winning Box: CENTER_WIN at (3,3)
 *
 * To match any alternate image variant (e.g., clockwise movement, 5x5 layout,
 * different X-marked squares, or longer inner routes), update ONLY this file.
 */
object BoardRouteConfig {

    enum class RouteDirection {
        COUNTER_CLOCKWISE,
        CLOCKWISE,
    }

    const val GRID_SIZE: Int = 7
    const val WINNING_BOX_NODE_ID: String = "CENTER_WIN"

    /** Change here if the reference arrows specify clockwise outer movement. */
    val ROUTE_DIRECTION: RouteDirection = RouteDirection.COUNTER_CLOCKWISE

    /**
     * Exact perimeter coordinates ordered counter-clockwise starting from Yellow Home (3,0).
     * Total = 24 outer nodes.
     */
    val OUTER_LOOP_COORDS_CCW: List<Pair<Int, Int>> = listOf(
        // Top row going left from Yellow Home (3,0) -> (0,0)
        3 to 0, 2 to 0, 1 to 0, 0 to 0,
        // Left column going down (0,1) -> (0,6) — passes Blue Home (0,3)
        0 to 1, 0 to 2, 0 to 3, 0 to 4, 0 to 5, 0 to 6,
        // Bottom row going right (1,6) -> (6,6) — passes Red Home (3,6)
        1 to 6, 2 to 6, 3 to 6, 4 to 6, 5 to 6, 6 to 6,
        // Right column going up (6,5) -> (6,0) — passes Green Home (6,3)
        6 to 5, 6 to 4, 6 to 3, 6 to 2, 6 to 1, 6 to 0,
        // Top row returning left to Yellow Home (5,0) -> (4,0)
        5 to 0, 4 to 0,
    )

    val OUTER_LOOP_COORDS: List<Pair<Int, Int>>
        get() = if (ROUTE_DIRECTION == RouteDirection.COUNTER_CLOCKWISE) {
            OUTER_LOOP_COORDS_CCW
        } else {
            listOf(OUTER_LOOP_COORDS_CCW.first()) + OUTER_LOOP_COORDS_CCW.drop(1).reversed()
        }

    /** Number of steps required to complete one full outer circuit back to own Home. */
    val OUTER_CIRCUIT_LENGTH: Int get() = OUTER_LOOP_COORDS.size

    /** Each player's Home safe square coordinate on the outer ring. */
    val HOME_SAFE_COORD_BY_PLAYER: Map<PlayerColor, Pair<Int, Int>> = mapOf(
        PlayerColor.YELLOW to (3 to 0),
        PlayerColor.BLUE to (0 to 3),
        PlayerColor.GREEN to (6 to 3),
        PlayerColor.RED to (3 to 6),
    )

    /** Additional X-marked safe squares on the outer loop (corners). */
    val EXTRA_SAFE_OUTER_COORDS: Set<Pair<Int, Int>> = setOf(
        0 to 0,
        0 to 6,
        6 to 6,
        6 to 0,
    )

    /**
     * Player-specific inner route nodes leading exclusively from each player's own
     * HOME_SAFE square to CENTER_WIN (3,3). No player can enter another's lane.
     */
    val INNER_ROUTE_COORDS_BY_PLAYER: Map<PlayerColor, List<Pair<Int, Int>>> = mapOf(
        PlayerColor.YELLOW to listOf(3 to 1, 3 to 2),
        PlayerColor.BLUE to listOf(1 to 3, 2 to 3),
        PlayerColor.GREEN to listOf(5 to 3, 4 to 3),
        PlayerColor.RED to listOf(3 to 5, 3 to 4),
    )

    /**
     * Decorative waiting yard positions (outside the active grid or inside quadrant bays)
     * for displaying gotiyan currently in HOME status.
     * Coordinates are in board-grid units (can sit comfortably inside the four 2x2 inner bays
     * or just outside the four midpoints — here placed symmetrically inside the four 2x2 bays
     * nearest each player's color, keeping the board compact and fully square!).
     */
    val HOME_YARD_SLOTS_BY_PLAYER: Map<PlayerColor, List<Pair<Float, Float>>> = mapOf(
        PlayerColor.YELLOW to listOf(1.25f to 1.25f, 1.75f to 1.25f, 1.25f to 1.75f, 1.75f to 1.75f),
        PlayerColor.GREEN to listOf(4.25f to 1.25f, 4.75f to 1.25f, 4.25f to 1.75f, 4.75f to 1.75f),
        PlayerColor.BLUE to listOf(1.25f to 4.25f, 1.75f to 4.25f, 1.25f to 4.75f, 1.75f to 4.75f),
        PlayerColor.RED to listOf(4.25f to 4.25f, 4.75f to 4.25f, 4.25f to 4.75f, 4.75f to 4.75f),
    )

    fun outerNodeId(col: Int, row: Int): String = "O_${col}_${row}"
    fun innerNodeId(color: PlayerColor, stepIndex: Int): String = "${color.name.first()}_IN_${stepIndex}"
    fun homeYardNodeId(color: PlayerColor, slotIndex: Int): String = "${color.name.first()}_YARD_${slotIndex}"

    fun buildDefaultBoardGraph(): BoardGraph {
        val nodes = linkedMapOf<String, BoardNode>()
        val outerIds = OUTER_LOOP_COORDS.map { (c, r) -> outerNodeId(c, r) }
        val homeOwnerByCoord = HOME_SAFE_COORD_BY_PLAYER.entries.associate { (color, coord) -> coord to color }

        // Build outer square route nodes
        OUTER_LOOP_COORDS.forEachIndexed { idx, (c, r) ->
            val id = outerIds[idx]
            val nextOuterId = outerIds[(idx + 1) % outerIds.size]
            val homeOwner = homeOwnerByCoord[c to r]
            val isCornerSafe = (c to r) in EXTRA_SAFE_OUTER_COORDS
            val isSafe = (homeOwner != null) || isCornerSafe
            val innerEntry = homeOwner?.let { innerNodeId(it, 1) }

            val nextMap = PlayerColor.entries.associate { it.playerId to nextOuterId }
            nodes[id] = BoardNode(
                nodeId = id,
                nodeType = if (homeOwner != null) NodeType.HOME_SAFE else NodeType.OUTER,
                xCoordinate = c.toFloat(),
                yCoordinate = r.toFloat(),
                isSafe = isSafe,
                ownerPlayerId = homeOwner?.playerId,
                nextNodeByPlayer = nextMap,
                innerEntryNodeId = innerEntry,
                isInnerRoute = false,
                isWinningBox = false,
                hasXMark = isSafe,
            )
        }

        // Build player-exclusive inner routes
        PlayerColor.entries.forEach { color ->
            val coords = INNER_ROUTE_COORDS_BY_PLAYER[color].orEmpty()
            coords.forEachIndexed { idx, (c, r) ->
                val step = idx + 1
                val id = innerNodeId(color, step)
                val nextId = if (idx < coords.lastIndex) {
                    innerNodeId(color, step + 1)
                } else {
                    WINNING_BOX_NODE_ID
                }
                nodes[id] = BoardNode(
                    nodeId = id,
                    nodeType = NodeType.INNER,
                    xCoordinate = c.toFloat(),
                    yCoordinate = r.toFloat(),
                    isSafe = true, // Inner routes are exclusive to their owner
                    ownerPlayerId = color.playerId,
                    nextNodeByPlayer = mapOf(color.playerId to nextId),
                    isInnerRoute = true,
                    isWinningBox = false,
                    hasXMark = false,
                )
            }
        }

        // Build central Winning Box
        nodes[WINNING_BOX_NODE_ID] = BoardNode(
            nodeId = WINNING_BOX_NODE_ID,
            nodeType = NodeType.WINNING_BOX,
            xCoordinate = 3f,
            yCoordinate = 3f,
            isSafe = true,
            ownerPlayerId = null,
            nextNodeByPlayer = emptyMap(),
            isInnerRoute = false,
            isWinningBox = true,
            hasXMark = true,
        )

        // Build Home yard nodes (visual waiting positions for HOME gotiyan)
        PlayerColor.entries.forEach { color ->
            HOME_YARD_SLOTS_BY_PLAYER[color].orEmpty().forEachIndexed { idx, (x, y) ->
                val id = homeYardNodeId(color, idx)
                val homeSafeCoord = HOME_SAFE_COORD_BY_PLAYER.getValue(color)
                val homeSafeId = outerNodeId(homeSafeCoord.first, homeSafeCoord.second)
                nodes[id] = BoardNode(
                    nodeId = id,
                    nodeType = NodeType.HOME_YARD,
                    xCoordinate = x,
                    yCoordinate = y,
                    isSafe = true,
                    ownerPlayerId = color.playerId,
                    nextNodeByPlayer = mapOf(color.playerId to homeSafeId),
                    isInnerRoute = false,
                    isWinningBox = false,
                    hasXMark = false,
                )
            }
        }

        return BoardGraph(
            gridSize = GRID_SIZE,
            outerLoopOrder = outerIds,
            nodes = nodes,
            winningBoxNodeId = WINNING_BOX_NODE_ID,
            homeSafeNodeByPlayer = HOME_SAFE_COORD_BY_PLAYER.map { (color, coord) ->
                color.playerId to outerNodeId(coord.first, coord.second)
            }.toMap(),
            innerRouteByPlayer = PlayerColor.entries.associate { color ->
                color.playerId to INNER_ROUTE_COORDS_BY_PLAYER[color].orEmpty().indices.map { idx ->
                    innerNodeId(color, idx + 1)
                }
            },
            homeYardNodesByPlayer = PlayerColor.entries.associate { color ->
                color.playerId to (0 until 4).map { idx -> homeYardNodeId(color, idx) }
            },
        )
    }
}
