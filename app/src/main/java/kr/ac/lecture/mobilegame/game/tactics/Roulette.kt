package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kotlin.math.abs
import kotlin.random.Random

/** 한 번 돌린 결과입니다. 보상 지급은 PlayScene이 합니다. */
class SpinResult(
    /** 가운데 칸 유닛(항상 받음). 한 줄 다시 돌리기에서 가운데 열이 아니면 null. */
    val centerUnit: UnitSpec?,
    /** 새로 맞은 줄마다 그 줄의 유닛(레벨 2로 받음). */
    val lineUnits: List<UnitSpec>,
)

/**
 * 3×3 룰렛입니다. 칸 번호는 row * 3 + column (왼쪽 위가 0)입니다.
 * - startSpin(): 세 열 모두 돌림(돈을 냄). 왼쪽 열부터 차례로 멈춥니다.
 * - startNudge(column): 한 열만 아래로 다시 돌림(라운드당 1회, 무료).
 * 다 멈춘 프레임에 update()가 true를 돌려주고, 그때 evaluate()로 결과를 받습니다.
 */
class Roulette(private val random: Random = Random.Default) {
    val cells = Array(9) { pickSymbol() }
    private val columnSpinLeft = FloatArray(3)
    private var scroll = 0f
    private var nudgedColumn = -1
    private var winningLines: List<Int> = emptyList()
    private var highlightLeft = 0f
    /** 이번 프레임에 멈춘 열 수(딸깍 소리용). */
    var columnsStoppedThisFrame = 0
        private set

    val isSpinning: Boolean
        get() {
            for (left in columnSpinLeft) if (left > 0f) return true
            return false
        }

    fun startSpin() {
        nudgedColumn = -1
        for (column in 0..2) {
            columnSpinLeft[column] = Roulette3x3.SPIN_SECONDS + column * Roulette3x3.COLUMN_STOP_DELAY
        }
        winningLines = emptyList()
    }

    fun startNudge(column: Int) {
        nudgedColumn = column
        columnSpinLeft[column] = Roulette3x3.SPIN_SECONDS * 0.8f
        winningLines = emptyList()
    }

    /** 회전이 이번 프레임에 끝났으면 true를 돌려줍니다. */
    fun update(deltaTime: Float): Boolean {
        highlightLeft = (highlightLeft - deltaTime).coerceAtLeast(0f)
        columnsStoppedThisFrame = 0
        if (!isSpinning) return false
        scroll += deltaTime / SYMBOL_SECONDS
        // 심볼 한 칸만큼 내려갈 때마다 위에서 새 심볼이 들어옵니다(릴이 아래로 도는 모습).
        while (scroll >= 1f) {
            scroll -= 1f
            for (column in 0..2) if (columnSpinLeft[column] > 0f) shiftDown(column)
        }
        for (column in 0..2) {
            if (columnSpinLeft[column] <= 0f) continue
            columnSpinLeft[column] -= deltaTime
            if (columnSpinLeft[column] <= 0f) columnsStoppedThisFrame += 1
        }
        if (!isSpinning) scroll = 0f
        return !isSpinning
    }

    private fun shiftDown(column: Int) {
        cells[6 + column] = cells[3 + column]
        cells[3 + column] = cells[column]
        cells[column] = pickSymbol()
    }

    /** 가로 3줄 + 세로 3줄 + 대각선 2줄, 총 8줄에서 같은 심볼 3개를 찾습니다. */
    fun evaluate(): SpinResult {
        val rewarded = mutableListOf<Int>()
        for (i in LINES.indices) {
            val line = LINES[i]
            val sameSymbol = cells[line[0]] === cells[line[1]] && cells[line[1]] === cells[line[2]]
            // 한 줄 다시 돌리기에서는 그 열(칸 번호 % 3)이 들어 있는 줄만 보상합니다.
            val touchesNudge = nudgedColumn < 0 || lineTouchesColumn(line, nudgedColumn)
            if (sameSymbol && touchesNudge) rewarded += i
        }
        winningLines = rewarded
        if (rewarded.isNotEmpty()) highlightLeft = HIGHLIGHT_SECONDS
        val lineUnits = mutableListOf<UnitSpec>()
        for (i in rewarded) lineUnits += cells[LINES[i][0]].unit
        // 가운데 칸 유닛은 전체 회전이거나 가운데 열을 다시 돌렸을 때만 받습니다.
        val giveCenter = nudgedColumn < 0 || nudgedColumn == 1
        return SpinResult(if (giveCenter) cells[CENTER].unit else null, lineUnits)
    }

    private fun lineTouchesColumn(line: IntArray, column: Int): Boolean {
        for (cell in line) if (cell % 3 == column) return true
        return false
    }

    /** 가중치(weight)가 큰 심볼일수록 자주 뽑힙니다. */
    private fun pickSymbol(): SymbolSpec {
        val symbols = Roulette3x3.SYMBOLS
        var totalWeight = 0
        for (symbol in symbols) totalWeight += symbol.weight
        var roll = random.nextInt(totalWeight)
        for (symbol in symbols) {
            roll -= symbol.weight
            if (roll < 0) return symbol
        }
        return symbols.last()
    }

    /** 손가락 위치가 몇 번째 열의 릴 위인지(아니면 null). */
    fun columnAt(x: Float, y: Float): Int? {
        if (!Layout.ROULETTE_FRAME.contains(x, y)) return null
        for (column in 0..2) {
            if (abs(x - Layout.rouletteX(column)) <= Layout.ROULETTE_CELL_WIDTH / 2f + 0.01f) return column
        }
        return null
    }

    /** 손가락 높이에서 가장 가까운 행(0~2). */
    fun rowAt(y: Float): Int {
        var best = 0
        for (row in 1..2) {
            if (abs(y - Layout.rouletteY(row)) < abs(y - Layout.rouletteY(best))) best = row
        }
        return best
    }

    /**
     * sellHighlight: 유닛을 끌고 있을 때 룰렛을 빨갛게 칠해 "여기 놓으면 판매"를 알려 줍니다.
     * nudgeReady: 한 줄 다시 돌리기를 쓸 수 있으면 열마다 아래 화살표를 깜빡입니다.
     */
    fun draw(renderer: Renderer2D, sprites: TacticsSprites, time: Float, sellHighlight: Boolean, nudgeReady: Boolean) {
        val frame = Layout.ROULETTE_FRAME
        renderer.drawBox(sprites.ui.slotFrame, frame, if (sellHighlight) SELL_TINT else Palette.WHITE)

        val blinkOn = (highlightLeft * 6f).toInt() % 2 == 0
        val step = Layout.ROULETTE_CELL_HEIGHT + 0.012f
        for (row in 0..2) for (column in 0..2) {
            val index = row * 3 + column
            val x = Layout.rouletteX(column)
            // 도는 열은 심볼을 아래로 미끄러뜨리고, 맨 아래 칸은 흐리게 해서 릴 밖으로 나가는 느낌을 줍니다.
            val spinning = columnSpinLeft[column] > 0f
            val y = Layout.rouletteY(row) - if (spinning) scroll * step else 0f
            val fade = if (spinning && row == 2) 1f - scroll else 1f
            val icon = sprites.ui.traitIcons[cells[index].unit.id]
            val width = Layout.ROULETTE_CELL_WIDTH * 0.72f
            renderer.drawSprite(icon, Vec2(x, y), Vec2(width, heightFor(icon, width)), tint = Color(1f, 1f, 1f, fade))
            if (highlightLeft > 0f && blinkOn && isOnWinningLine(index)) {
                renderer.outlineRect(x, Layout.rouletteY(row), Layout.ROULETTE_CELL_WIDTH, Layout.ROULETTE_CELL_HEIGHT, 0.012f, Palette.GOLD)
            }
        }
        if (nudgeReady && !isSpinning && (time * 2.5f).toInt() % 2 == 0) {
            val arrow = sprites.ui.arrow
            for (column in 0..2) {
                renderer.drawSprite(arrow, Vec2(Layout.rouletteX(column), frame.maxY - 0.008f), Vec2(0.06f, heightFor(arrow, 0.06f)))
            }
        }
    }

    private fun isOnWinningLine(cell: Int): Boolean {
        for (line in winningLines) if (cell in LINES[line]) return true
        return false
    }

    private companion object {
        /** 심볼이 한 칸 내려가는 데 걸리는 시간(초). */
        const val SYMBOL_SECONDS = 0.06f
        const val HIGHLIGHT_SECONDS = 1.5f
        /** 가운데 칸의 유닛은 항상 받습니다. */
        const val CENTER = 4
        val SELL_TINT = Color(1f, 0.5f, 0.5f)
        val LINES = listOf(
            intArrayOf(0, 1, 2), intArrayOf(3, 4, 5), intArrayOf(6, 7, 8),
            intArrayOf(0, 3, 6), intArrayOf(1, 4, 7), intArrayOf(2, 5, 8),
            intArrayOf(0, 4, 8), intArrayOf(2, 4, 6),
        )
    }
}
