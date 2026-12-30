package com.chhari.game.board

/**
 * Immutable graph representation of the Chhari board used exclusively by the game engine
 * and rendered cleanly by the Compose Canvas renderer.
 */
data class BoardGraph(
    val gridSize: Int,
    val outerLoopOrder: List<String>,
    val nodes: Map<String, BoardNode>,
    val winningBoxNodeId: String,
    val homeSafeNodeByPlayer: Map<String, String>,
    val innerRouteByPlayer: Map<String, List<String>>,
    val homeYardNodesByPlayer: Map<String, List<String>>,
) {
    val outerCircuitLength: Int get() = outerLoopOrder.size

    fun getNode(nodeId: String): BoardNode =
        nodes[nodeId] ?: error("Unknown board node: $nodeId")

    fun findNode(nodeId: String): BoardNode? = nodes[nodeId]

    fun homeSafeNodeId(playerId: String): String =
        homeSafeNodeByPlayer[playerId] ?: error("No home safe node for $playerId")

    fun innerRoute(playerId: String): List<String> =
        innerRouteByPlayer[playerId].orEmpty()

    fun innerRouteLength(playerId: String): Int =
        innerRoute(playerId).size + 1 // inner nodes + WINNING_BOX

    fun isSafeSquare(nodeId: String): Boolean = nodes[nodeId]?.isSafe == true

    fun isInnerRouteOwnedBy(nodeId: String, playerId: String): Boolean {
        val node = nodes[nodeId] ?: return false
        return node.isInnerRoute && node.ownerPlayerId == playerId
    }

    fun isOtherPlayerInnerRoute(nodeId: String, playerId: String): Boolean {
        val node = nodes[nodeId] ?: return false
        return node.isInnerRoute && node.ownerPlayerId != playerId
    }

    fun nextOuterNode(currentNodeId: String, playerId: String): String? {
        val node = nodes[currentNodeId] ?: return null
        if (node.isInnerRoute || node.isWinningBox || node.nodeType == NodeType.HOME_YARD) return null
        return node.nextNodeByPlayer[playerId]
    }

    fun nextInnerNode(currentNodeId: String, playerId: String): String? {
        val node = nodes[currentNodeId] ?: return null
        if (node.nodeType == NodeType.HOME_SAFE && node.ownerPlayerId == playerId) {
            return node.innerEntryNodeId
        }
        if (node.isInnerRoute && node.ownerPlayerId == playerId) {
            return node.nextNodeByPlayer[playerId]
        }
        return null
    }

    fun homeYardSlot(playerId: String, slotIndex: Int): String =
        homeYardNodesByPlayer[playerId]?.getOrNull(slotIndex)
            ?: homeSafeNodeId(playerId)

    /** Returns the list of node coordinates to animate a path cleanly. */
    fun coordsForPath(path: List<String>): List<Pair<Float, Float>> =
        path.mapNotNull { id -> nodes[id]?.let { it.xCoordinate to it.yCoordinate } }

    companion object {
        val Default: BoardGraph by lazy { BoardRouteConfig.buildDefaultBoardGraph() }
    }
}
