package com.chhari.game.teams

import com.chhari.game.game_engine.Goti
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_rules.GameMode
import com.chhari.game.players.Player
import com.chhari.game.players.PlayerColor
import kotlinx.serialization.Serializable

/**
 * Team 2-vs-2 assignments:
 * - Team A: Yellow + Red
 * - Team B: Blue + Green
 */
@Serializable
data class Team(
    val teamId: String,
    val nameKey: String,
    val memberPlayerIds: List<String>,
)

object TeamManager {
    const val TEAM_A_ID = "team_a"
    const val TEAM_B_ID = "team_b"

    fun defaultTeams(): List<Team> = listOf(
        Team(
            teamId = TEAM_A_ID,
            nameKey = "team_a",
            memberPlayerIds = listOf(PlayerColor.YELLOW.playerId, PlayerColor.RED.playerId),
        ),
        Team(
            teamId = TEAM_B_ID,
            nameKey = "team_b",
            memberPlayerIds = listOf(PlayerColor.BLUE.playerId, PlayerColor.GREEN.playerId),
        ),
    )

    fun teamIdFor(color: PlayerColor, gameMode: GameMode): String? {
        if (gameMode != GameMode.TEAM_2V2) return null
        return when (color) {
            PlayerColor.YELLOW, PlayerColor.RED -> TEAM_A_ID
            PlayerColor.BLUE, PlayerColor.GREEN -> TEAM_B_ID
        }
    }

    fun areTeammates(
        playerAId: String,
        playerBId: String,
        players: List<Player>,
        gameMode: GameMode,
    ): Boolean {
        if (gameMode != GameMode.TEAM_2V2 || playerAId == playerBId) return false
        val a = players.find { it.playerId == playerAId } ?: return false
        val b = players.find { it.playerId == playerBId } ?: return false
        return a.teamId != null && a.teamId == b.teamId
    }

    fun areOpponents(
        playerAId: String,
        playerBId: String,
        players: List<Player>,
        gameMode: GameMode,
    ): Boolean {
        if (playerAId == playerBId) return false
        return !areTeammates(playerAId, playerBId, players, gameMode)
    }
}

/**
 * Recomputes teammate stack & protection flags strictly from goti node positions.
 * Rule: In Team 2-vs-2 mode, when a player places a goti on top of a teammate's goti
 * on the same playable board node, both become stacked and protected from opponents.
 */
object StackManager {
    fun recomputeStacks(
        gotiyan: List<Goti>,
        players: List<Player>,
        gameMode: GameMode,
    ): List<Goti> {
        val reset = gotiyan.map { g ->
            g.copy(isStacked = false, stackPartnerGotiId = null, isProtected = false)
        }
        if (gameMode != GameMode.TEAM_2V2) return reset

        val byNode = reset
            .filter { (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI) && it.currentNodeId != null }
            .groupBy { it.currentNodeId!! }

        val updates = mutableMapOf<String, Triple<Boolean, String?, Boolean>>()
        for ((_, group) in byNode) {
            if (group.size < 2) continue
            for (g in group) {
                val teammatePartner = group.firstOrNull { other ->
                    other.gotiId != g.gotiId &&
                        TeamManager.areTeammates(g.ownerPlayerId, other.ownerPlayerId, players, gameMode)
                }
                if (teammatePartner != null) {
                    updates[g.gotiId] = Triple(true, teammatePartner.gotiId, true)
                }
            }
        }

        return reset.map { g ->
            val u = updates[g.gotiId]
            if (u != null) {
                g.copy(isStacked = u.first, stackPartnerGotiId = u.second, isProtected = u.third)
            } else {
                g
            }
        }
    }

    /**
     * Checks whether a given node holds a protected teammate stack belonging to the opposing team.
     */
    fun isProtectedFromAttacker(
        attackerPlayerId: String,
        nodeId: String,
        gotiyan: List<Goti>,
        players: List<Player>,
        gameMode: GameMode,
    ): Boolean {
        if (gameMode != GameMode.TEAM_2V2) return false
        val occupants = gotiyan.filter {
            it.currentNodeId == nodeId && (it.status == GotiStatus.KACHI || it.status == GotiStatus.PAKKI)
        }
        val opponentOwners = occupants
            .map { it.ownerPlayerId }
            .filter { TeamManager.areOpponents(attackerPlayerId, it, players, gameMode) }
            .distinct()
        if (opponentOwners.size >= 2) {
            // Verify at least two opponent owners on the node are teammates of each other
            for (i in opponentOwners.indices) {
                for (j in i + 1 until opponentOwners.size) {
                    if (TeamManager.areTeammates(opponentOwners[i], opponentOwners[j], players, gameMode)) {
                        return true
                    }
                }
            }
        }
        return false
    }
}
