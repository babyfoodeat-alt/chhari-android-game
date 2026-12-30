package com.chhari.game.animations

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import com.chhari.game.board.BoardGraph
import com.chhari.game.board.BoardNode
import com.chhari.game.board.NodeType
import com.chhari.game.game_engine.GameState
import com.chhari.game.game_engine.Goti
import com.chhari.game.game_engine.GotiStatus
import com.chhari.game.game_rules.LegalMoveOption
import com.chhari.game.players.PlayerColor
import com.chhari.game.ui.ChhariColors
import com.chhari.game.ui.composeDark
import com.chhari.game.ui.composeLight
import com.chhari.game.ui.composePrimary
import kotlin.math.hypot

/**
 * High-quality responsive Compose Canvas renderer for the Chhari 7x7 wooden board.
 * Draws:
 * - Carved wooden frame with antique brass trim & wood grain striations
 * - Outer square route nodes with X-marked safe squares
 * - Directional arrows showing player movement direction
 * - Four colored Home waiting yards & Home safe medallions
 * - Four player-exclusive colored inner routes leading to the central Winning Box
 * - Route-lock indicators at each player's inner-route entrance
 * - Predicted path dots & destination highlight for the currently selected move
 * - All 16 gotiyan with 3D shading, Pakki golden crown rings, selection glow,
 *   and unmistakable twin-disc protected stack visuals in Team 2-vs-2 mode
 */
@Composable
fun ChhariBoardCanvas(
    state: GameState,
    board: BoardGraph,
    eligibleGotiIds: Set<String>,
    selectedGotiId: String?,
    previewMove: LegalMoveOption?,
    animatedGotiPositions: Map<String, Pair<Float, Float>>,
    pulsePhase: Float,
    captureFlashNodeId: String?,
    onGotiTapped: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var boardPx by remember { mutableStateOf(Size.Zero) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(state.gotiStates, eligibleGotiIds, boardPx) {
                detectTapGestures { tap ->
                    if (boardPx.width <= 0f) return@detectTapGestures
                    val margin = boardPx.width * 0.048f
                    val innerSize = boardPx.width - margin * 2f
                    val cell = innerSize / board.gridSize

                    fun centerOf(col: Float, row: Float): Offset = Offset(
                        x = margin + (col + 0.5f) * cell,
                        y = margin + (row + 0.5f) * cell,
                    )

                    // Find closest eligible goti within generous touch radius
                    var bestId: String? = null
                    var bestDist = cell * 0.62f

                    // Prefer active player's eligible gotiyan first
                    val candidates = state.gotiStates.filter { it.gotiId in eligibleGotiIds }
                    val byNode = candidates.groupBy { it.currentNodeId ?: "" }
                    for (goti in candidates) {
                        val anim = animatedGotiPositions[goti.gotiId]
                        val node = goti.currentNodeId?.let { board.findNode(it) }
                        val base = when {
                            anim != null -> centerOf(anim.first, anim.second)
                            node != null -> centerOf(node.xCoordinate, node.yCoordinate)
                            else -> continue
                        }
                        val group = byNode[goti.currentNodeId ?: ""].orEmpty()
                        val offset = gotiGroupOffset(group.indexOf(goti), group.size, cell)
                        val dist = hypot((tap.x - (base.x + offset.x)).toDouble(), (tap.y - (base.y + offset.y)).toDouble()).toFloat()
                        if (dist < bestDist) {
                            bestDist = dist
                            bestId = goti.gotiId
                        }
                    }

                    if (bestId != null) {
                        onGotiTapped(bestId)
                    }
                }
            }
    ) {
        boardPx = size
        val side = size.minDimension
        val margin = side * 0.048f
        val innerSize = side - margin * 2f
        val cell = innerSize / board.gridSize

        fun cellTopLeft(col: Float, row: Float) = Offset(margin + col * cell, margin + row * cell)
        fun cellCenter(col: Float, row: Float) = Offset(margin + (col + 0.5f) * cell, margin + (row + 0.5f) * cell)

        // 1. Outer carved mahogany/walnut wooden frame
        drawRoundRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF6B3E20), Color(0xFF432512), Color(0xFF5A3319))
            ),
            topLeft = Offset.Zero,
            size = Size(side, side),
            cornerRadius = CornerRadius(side * 0.045f),
        )
        // Subtle wood grain lines on border
        for (i in 1..14) {
            val y = side * (i / 15f)
            drawLine(
                color = Color(0x16000000),
                start = Offset(side * 0.02f, y),
                end = Offset(side * 0.98f, y),
                strokeWidth = 1.5f,
            )
        }
        // Brass inlay frame border
        drawRoundRect(
            color = ChhariColors.BrassGold,
            topLeft = Offset(margin * 0.65f, margin * 0.65f),
            size = Size(side - margin * 1.3f, side - margin * 1.3f),
            cornerRadius = CornerRadius(side * 0.025f),
            style = Stroke(width = side * 0.008f),
        )
        // Inner board bed
        drawRect(
            color = Color(0xFF3E2414),
            topLeft = Offset(margin, margin),
            size = Size(innerSize, innerSize),
        )

        // 2. Four quadrant decorative Home waiting bays (2x2 each)
        val quadrantDefs = listOf(
            Triple(PlayerColor.YELLOW, 1f, 1f),
            Triple(PlayerColor.GREEN, 4f, 1f),
            Triple(PlayerColor.BLUE, 1f, 4f),
            Triple(PlayerColor.RED, 4f, 4f),
        )
        for ((color, startCol, startRow) in quadrantDefs) {
            val tl = cellTopLeft(startCol, startRow)
            val baySize = cell * 2f
            drawRoundRect(
                color = color.composePrimary().copy(alpha = 0.22f),
                topLeft = Offset(tl.x + cell * 0.07f, tl.y + cell * 0.07f),
                size = Size(baySize - cell * 0.14f, baySize - cell * 0.14f),
                cornerRadius = CornerRadius(cell * 0.22f),
            )
            drawRoundRect(
                color = color.composePrimary().copy(alpha = 0.68f),
                topLeft = Offset(tl.x + cell * 0.07f, tl.y + cell * 0.07f),
                size = Size(baySize - cell * 0.14f, baySize - cell * 0.14f),
                cornerRadius = CornerRadius(cell * 0.22f),
                style = Stroke(width = cell * 0.045f),
            )
            // Small circular waiting slots for 4 HOME gotiyan
            val slotNodes = board.homeYardNodesByPlayer[color.playerId].orEmpty()
            slotNodes.forEach { slotId ->
                val sn = board.getNode(slotId)
                val sc = cellCenter(sn.xCoordinate, sn.yCoordinate)
                drawCircle(
                    color = Color(0x38000000),
                    radius = cell * 0.20f,
                    center = sc,
                )
                drawCircle(
                    color = color.composeLight().copy(alpha = 0.55f),
                    radius = cell * 0.20f,
                    center = sc,
                    style = Stroke(width = 1.6f),
                )
            }
        }

        // 3. Draw playable board squares (outer loop + player inner lanes)
        val outerSet = board.outerLoopOrder
        outerSet.forEachIndexed { idx, nodeId ->
            val node = board.getNode(nodeId)
            val tl = cellTopLeft(node.xCoordinate, node.yCoordinate)
            val ownerColor = node.ownerPlayerId?.let { ownerId ->
                PlayerColor.entries.firstOrNull { it.playerId == ownerId }
            }
            val fill = when {
                ownerColor != null -> ownerColor.composePrimary().copy(alpha = 0.42f)
                idx % 2 == 0 -> ChhariColors.Parchment
                else -> ChhariColors.ParchmentAlt
            }
            drawBoardCell(tl, cell, fill, ChhariColors.CarvedWood)

            // X-marked safe square motif
            if (node.hasXMark) {
                val markColor = ownerColor?.composeDark() ?: ChhariColors.SafeXMark
                drawXMark(tl, cell, markColor)
            }
            // Tiny directional flow chevron on outer path edges
            if (idx % 3 == 1 && ownerColor == null) {
                val nextId = board.outerLoopOrder[(idx + 1) % board.outerLoopOrder.size]
                val nextNode = board.getNode(nextId)
                drawDirectionChevron(
                    center = cellCenter(node.xCoordinate, node.yCoordinate),
                    dx = nextNode.xCoordinate - node.xCoordinate,
                    dy = nextNode.yCoordinate - node.yCoordinate,
                    cell = cell,
                    color = Color(0x665B371B),
                )
            }
        }

        // 4. Player-exclusive colored inner routes
        PlayerColor.entries.forEach { color ->
            val unlocked = state.isInnerRouteUnlocked(color.playerId)
            val lane = board.innerRoute(color.playerId)
            lane.forEachIndexed { idx, nodeId ->
                val node = board.getNode(nodeId)
                val tl = cellTopLeft(node.xCoordinate, node.yCoordinate)
                drawBoardCell(
                    tl = tl,
                    cell = cell,
                    fill = color.composePrimary().copy(alpha = if (unlocked) 0.72f else 0.34f),
                    stroke = color.composeDark(),
                )
                // Arrow pointing inward toward CENTER_WIN
                val dx = 3f - node.xCoordinate
                val dy = 3f - node.yCoordinate
                val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                drawDirectionChevron(
                    center = cellCenter(node.xCoordinate, node.yCoordinate),
                    dx = dx / len,
                    dy = dy / len,
                    cell = cell,
                    color = Color.White.copy(alpha = if (unlocked) 0.85f else 0.4f),
                )
                // Draw subtle lock dot on first inner cell when Kutt Required lock is closed
                if (idx == 0 && !unlocked) {
                    val c = cellCenter(node.xCoordinate, node.yCoordinate)
                    drawCircle(color = Color(0xAA23120A), radius = cell * 0.16f, center = c)
                    drawCircle(color = ChhariColors.BrightGold, radius = cell * 0.08f, center = Offset(c.x, c.y + cell * 0.02f))
                    drawArc(
                        color = ChhariColors.BrightGold,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(c.x - cell * 0.06f, c.y - cell * 0.10f),
                        size = Size(cell * 0.12f, cell * 0.12f),
                        style = Stroke(width = 2.2f),
                    )
                }
            }
        }

        // 5. Central Winning Box (4 colored triangles meeting at golden star center)
        val winNode = board.getNode(board.winningBoxNodeId)
        val wtl = cellTopLeft(winNode.xCoordinate, winNode.yCoordinate)
        val wc = cellCenter(winNode.xCoordinate, winNode.yCoordinate)
        drawWinningBox(wtl, wc, cell)

        // 6. Capture flash overlay
        if (captureFlashNodeId != null) {
            val fn = board.findNode(captureFlashNodeId)
            if (fn != null) {
                val fc = cellCenter(fn.xCoordinate, fn.yCoordinate)
                drawCircle(
                    color = ChhariColors.DangerRed.copy(alpha = 0.48f * (1f - pulsePhase * 0.5f)),
                    radius = cell * (0.48f + pulsePhase * 0.25f),
                    center = fc,
                )
            }
        }

        // 7. Preview path dots & predicted destination ring
        if (previewMove != null) {
            previewMove.pathNodeIds.forEachIndexed { i, nId ->
                val node = board.findNode(nId) ?: return@forEachIndexed
                val c = cellCenter(node.xCoordinate, node.yCoordinate)
                if (i == previewMove.pathNodeIds.lastIndex) {
                    val ringColor = if (previewMove.willCaptureGotiIds.isNotEmpty()) {
                        ChhariColors.DangerRed
                    } else {
                        ChhariColors.BrightGold
                    }
                    drawCircle(
                        color = ringColor.copy(alpha = 0.32f),
                        radius = cell * 0.44f,
                        center = c,
                    )
                    drawCircle(
                        color = ringColor,
                        radius = cell * 0.44f,
                        center = c,
                        style = Stroke(width = cell * 0.08f),
                    )
                } else {
                    drawCircle(
                        color = ChhariColors.BrightGold.copy(alpha = 0.85f),
                        radius = cell * 0.12f,
                        center = c,
                    )
                }
            }
        }

        // 8. Draw all 16 gotiyan (grouped neatly so stacks & shared squares are always visible!)
        val nonFinished = state.gotiStates.filter { it.status != GotiStatus.FINISHED }
        val byNode = nonFinished.groupBy { it.currentNodeId ?: "" }
        nonFinished.forEach { goti ->
            val anim = animatedGotiPositions[goti.gotiId]
            val node = goti.currentNodeId?.let { board.findNode(it) } ?: return@forEach
            val base = if (anim != null) cellCenter(anim.first, anim.second) else cellCenter(node.xCoordinate, node.yCoordinate)
            val group = byNode[goti.currentNodeId.orEmpty()].orEmpty()
            val offset = if (anim != null) Offset.Zero else gotiGroupOffset(group.indexOf(goti), group.size, cell)
            val center = base + offset
            val color = state.players.firstOrNull { it.playerId == goti.ownerPlayerId }?.playerColor ?: PlayerColor.YELLOW
            val isEligible = goti.gotiId in eligibleGotiIds
            val isSelected = goti.gotiId == selectedGotiId
            val tokenRadius = when {
                goti.status == GotiStatus.HOME -> cell * 0.21f
                group.size >= 2 -> cell * 0.24f
                else -> cell * 0.31f
            }

            drawGotiToken(
                center = center,
                radius = tokenRadius,
                playerColor = color,
                isPakki = goti.status == GotiStatus.PAKKI,
                isProtectedStack = goti.isProtected && goti.isStacked,
                isEligible = isEligible,
                isSelected = isSelected,
                pulsePhase = pulsePhase,
            )
        }

        // 9. Draw small count badges for finished gotiyan inside central Winning Box corners
        val finishedByPlayer = state.gotiStates
            .filter { it.status == GotiStatus.FINISHED }
            .groupBy { it.ownerPlayerId }
        PlayerColor.entries.forEach { pColor ->
            val finishedList = finishedByPlayer[pColor.playerId].orEmpty()
            if (finishedList.isNotEmpty()) {
                val anchor = when (pColor) {
                    PlayerColor.YELLOW -> Offset(wc.x, wc.y - cell * 0.27f)
                    PlayerColor.BLUE -> Offset(wc.x - cell * 0.27f, wc.y)
                    PlayerColor.GREEN -> Offset(wc.x + cell * 0.27f, wc.y)
                    PlayerColor.RED -> Offset(wc.x, wc.y + cell * 0.27f)
                }
                finishedList.forEachIndexed { idx, _ ->
                    val miniOff = Offset(
                        x = ((idx % 2) - 0.5f) * cell * 0.14f,
                        y = ((idx / 2) - 0.5f) * cell * 0.14f,
                    )
                    drawCircle(color = Color(0x88000000), radius = cell * 0.08f, center = anchor + miniOff + Offset(1f, 1f))
                    drawCircle(color = pColor.composePrimary(), radius = cell * 0.075f, center = anchor + miniOff)
                    drawCircle(color = Color.White, radius = cell * 0.075f, center = anchor + miniOff, style = Stroke(width = 1.2f))
                }
            }
        }
    }
}

private fun gotiGroupOffset(index: Int, total: Int, cell: Float): Offset {
    if (total <= 1) return Offset.Zero
    if (total == 2) {
        val d = cell * 0.14f
        return if (index == 0) Offset(-d, -d * 0.55f) else Offset(d, d * 0.55f)
    }
    val d = cell * 0.17f
    return when (index % 4) {
        0 -> Offset(-d, -d)
        1 -> Offset(d, -d)
        2 -> Offset(-d, d)
        else -> Offset(d, d)
    }
}

private fun DrawScope.drawBoardCell(tl: Offset, cell: Float, fill: Color, stroke: Color) {
    drawRect(color = fill, topLeft = tl, size = Size(cell, cell))
    drawRect(
        color = stroke.copy(alpha = 0.72f),
        topLeft = tl,
        size = Size(cell, cell),
        style = Stroke(width = (cell * 0.032f).coerceAtLeast(1.4f)),
    )
}

private fun DrawScope.drawXMark(tl: Offset, cell: Float, color: Color) {
    val pad = cell * 0.16f
    val sw = (cell * 0.055f).coerceAtLeast(2.0f)
    drawLine(
        color = color.copy(alpha = 0.62f),
        start = Offset(tl.x + pad, tl.y + pad),
        end = Offset(tl.x + cell - pad, tl.y + cell - pad),
        strokeWidth = sw,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color.copy(alpha = 0.62f),
        start = Offset(tl.x + cell - pad, tl.y + pad),
        end = Offset(tl.x + pad, tl.y + cell - pad),
        strokeWidth = sw,
        cap = StrokeCap.Round,
    )
}

private fun DrawScope.drawDirectionChevron(
    center: Offset,
    dx: Float,
    dy: Float,
    cell: Float,
    color: Color,
) {
    val s = cell * 0.16f
    val px = -dy
    val py = dx
    val path = Path().apply {
        moveTo(center.x - dx * s * 0.5f + px * s * 0.8f, center.y - dy * s * 0.5f + py * s * 0.8f)
        lineTo(center.x + dx * s * 0.7f, center.y + dy * s * 0.7f)
        lineTo(center.x - dx * s * 0.5f - px * s * 0.8f, center.y - dy * s * 0.5f - py * s * 0.8f)
    }
    drawPath(path, color = color, style = Stroke(width = (cell * 0.045f).coerceAtLeast(1.6f), cap = StrokeCap.Round))
}

private fun DrawScope.drawWinningBox(wtl: Offset, wc: Offset, cell: Float) {
    val r = Offset(wtl.x + cell, wtl.y)
    val br = Offset(wtl.x + cell, wtl.y + cell)
    val bl = Offset(wtl.x, wtl.y + cell)

    // Top triangle (Yellow)
    drawPath(Path().apply { moveTo(wtl.x, wtl.y); lineTo(r.x, r.y); lineTo(wc.x, wc.y); close() }, PlayerColor.YELLOW.composePrimary())
    // Left triangle (Blue)
    drawPath(Path().apply { moveTo(wtl.x, wtl.y); lineTo(bl.x, bl.y); lineTo(wc.x, wc.y); close() }, PlayerColor.BLUE.composePrimary())
    // Right triangle (Green)
    drawPath(Path().apply { moveTo(r.x, r.y); lineTo(br.x, br.y); lineTo(wc.x, wc.y); close() }, PlayerColor.GREEN.composePrimary())
    // Bottom triangle (Red)
    drawPath(Path().apply { moveTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(wc.x, wc.y); close() }, PlayerColor.RED.composePrimary())

    // Inner gold star border
    drawRect(color = ChhariColors.BrightGold, topLeft = wtl, size = Size(cell, cell), style = Stroke(width = cell * 0.065f))
    drawCircle(color = ChhariColors.DeepWalnut, radius = cell * 0.14f, center = wc)
    drawCircle(color = ChhariColors.BrightGold, radius = cell * 0.10f, center = wc)
}

private fun DrawScope.drawGotiToken(
    center: Offset,
    radius: Float,
    playerColor: PlayerColor,
    isPakki: Boolean,
    isProtectedStack: Boolean,
    isEligible: Boolean,
    isSelected: Boolean,
    pulsePhase: Float,
) {
    // Eligible pulsing halo
    if (isEligible || isSelected) {
        val ringR = radius * (if (isSelected) 1.38f else 1.18f + pulsePhase * 0.18f)
        drawCircle(
            color = (if (isSelected) ChhariColors.BrightGold else Color.White)
                .copy(alpha = if (isSelected) 0.85f else 0.65f - pulsePhase * 0.3f),
            radius = ringR,
            center = center,
            style = Stroke(width = (radius * 0.22f).coerceAtLeast(2.4f)),
        )
    }

    // Soft cast shadow
    drawCircle(
        color = Color(0x66000000),
        radius = radius * 1.02f,
        center = Offset(center.x + radius * 0.14f, center.y + radius * 0.20f),
    )

    // Protected stack golden shield ring
    if (isProtectedStack) {
        drawCircle(
            color = ChhariColors.BrightGold,
            radius = radius * 1.16f,
            center = center,
            style = Stroke(width = (radius * 0.18f).coerceAtLeast(2.0f)),
        )
    }

    // Carved 3D goti disc body
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(playerColor.composeLight(), playerColor.composePrimary(), playerColor.composeDark()),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.45f,
        ),
        radius = radius,
        center = center,
    )

    // Outer wooden edge
    drawCircle(
        color = if (isPakki) ChhariColors.BrightGold else Color(0xCCFFFFFF),
        radius = radius,
        center = center,
        style = Stroke(width = if (isPakki) radius * 0.24f else radius * 0.12f),
    )

    // Inner medallion ring (distinguishes PAKKI with a solid gold center star dot!)
    if (isPakki) {
        drawCircle(
            color = ChhariColors.BrightGold,
            radius = radius * 0.42f,
            center = center,
        )
        drawCircle(
            color = ChhariColors.DeepWalnut,
            radius = radius * 0.18f,
            center = center,
        )
    } else {
        drawCircle(
            color = Color(0x45FFFFFF),
            radius = radius * 0.46f,
            center = center,
            style = Stroke(width = 1.4f),
        )
    }
}
