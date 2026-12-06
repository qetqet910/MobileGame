package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D

/** 보드나 대기열에 있는 유닛 하나입니다. 보드 위에서는 움직이지 않으므로 GameObject가 아닙니다. */
class BoardUnit(val spec: UnitSpec, var level: Int)

/**
 * 5×4 보드와 대기열을 관리합니다. 보드 칸 번호는 row * 5 + column 입니다.
 * 같은 종류·같은 레벨 유닛이 3기 모이면 자동으로 합쳐 레벨을 올립니다.
 */
class Army {
    val board = arrayOfNulls<BoardUnit>(Layout.BOARD_COLUMNS * Layout.BOARD_ROWS)
    val bench = arrayOfNulls<BoardUnit>(Layout.BENCH_SIZE)
    /** 지금까지 승급한 횟수. PlayScene이 늘어난 것을 보고 승급 효과음을 냅니다. */
    var promotions = 0
        private set
    /** 방금 합성된 유닛을 잠깐 반짝이게 합니다. */
    private var mergeFlashUnit: BoardUnit? = null
    private var mergeFlashLeft = 0f

    fun unitAt(slot: Slot): BoardUnit? = if (slot.onBoard) board[slot.index] else bench[slot.index]

    fun put(slot: Slot, unit: BoardUnit?) {
        if (slot.onBoard) board[slot.index] = unit else bench[slot.index] = unit
    }

    /** 두 칸의 유닛을 바꿉니다. 빈칸으로 옮기는 것도 같은 동작입니다. */
    fun swap(from: Slot, to: Slot) {
        val moving = unitAt(from)
        put(from, unitAt(to))
        put(to, moving)
    }

    /** 새 유닛을 대기열에 넣습니다. 대기열이 꽉 찼으면 false를 돌려줍니다. */
    fun add(spec: UnitSpec, level: Int): Boolean {
        val free = bench.indexOfFirst { it == null }
        if (free < 0) return false
        bench[free] = BoardUnit(spec, level)
        mergeAll()
        return true
    }

    fun sell(slot: Slot): Int {
        val unit = unitAt(slot) ?: return 0
        put(slot, null)
        return Units.SELL_GOLD[unit.level - 1]
    }

    /** 같은 종류·같은 레벨이 3기 이상이면 한 기만 남기고 레벨을 올립니다. 연쇄 합성도 처리합니다. */
    private fun mergeAll() {
        var merged = true
        while (merged) {
            merged = false
            for (spec in Units.ALL) {
                for (level in 1 until Units.MAX_LEVEL) {
                    if (mergeOnce(spec, level)) merged = true
                }
            }
        }
    }

    private fun mergeOnce(spec: UnitSpec, level: Int): Boolean {
        val same = mutableListOf<BoardUnit>()
        for (unit in board) if (unit != null && unit.spec == spec && unit.level == level) same += unit
        for (unit in bench) if (unit != null && unit.spec == spec && unit.level == level) same += unit
        if (same.size < 3) return false
        // 보드에 있는 유닛이 목록 앞에 있으므로 보드 쪽을 남기고, 뒤의 두 기를 없앱니다.
        val keep = same[0]
        remove(same[1])
        remove(same[2])
        keep.level += 1
        promotions += 1
        mergeFlashUnit = keep
        mergeFlashLeft = 0.6f
        return true
    }

    private fun remove(unit: BoardUnit) {
        for (i in board.indices) if (board[i] === unit) board[i] = null
        for (i in bench.indices) if (bench[i] === unit) bench[i] = null
    }

    /** 보드에 같은 유닛이 몇 기 있는지 셉니다(시너지 계산용). */
    fun boardCount(spec: UnitSpec): Int = board.count { it?.spec == spec }

    fun damageBonus(spec: UnitSpec): Float =
        if (boardCount(spec) >= Synergy.SAME_TYPE_COUNT) Synergy.SAME_TYPE_DAMAGE_BONUS else 0f

    fun cooldownMultiplier(): Float {
        for (spec in Units.ALL) if (boardCount(spec) == 0) return 1f
        return Synergy.ALL_TYPES_COOLDOWN_MULTIPLIER
    }

    fun update(deltaTime: Float) {
        mergeFlashLeft -= deltaTime
    }

    /** 대기열 5칸. hidden 칸의 유닛은 그리지 않습니다(드래그 중인 유닛은 손가락 위치에 따로 그립니다). */
    fun drawBench(renderer: Renderer2D, sprites: TacticsSprites, hidden: Slot?, time: Float) {
        for (i in bench.indices) {
            val x = Layout.benchX(i)
            val y = Layout.BENCH_Y
            renderer.drawSprite(sprites.ui.benchSlot, Vec2(x, y), Vec2(Layout.BENCH_CELL_WIDTH, Layout.BENCH_CELL_HEIGHT))
            val unit = bench[i] ?: continue
            if (hidden == Slot(onBoard = false, index = i)) continue
            Icons.drawUnit(renderer, sprites, unit.spec, unit.level, x, y + 0.012f, Layout.BENCH_CELL_WIDTH * 0.6f, time)
            Icons.drawLevelPips(renderer, unit.level, x, y - Layout.BENCH_CELL_HEIGHT * 0.4f, Layout.BENCH_CELL_WIDTH * 0.6f)
            if (unit === mergeFlashUnit && mergeFlashLeft > 0f) {
                renderer.outlineRect(x, y, Layout.BENCH_CELL_WIDTH, Layout.BENCH_CELL_HEIGHT, 0.012f, Palette.GOLD)
            }
        }
    }

    /**
     * 준비 단계에서 전투 화면 땅 위에 5×4 격자와 배치된 유닛을 그립니다(offsetX = -카메라 x).
     * 먼 줄부터 그려야 가까운 줄 유닛이 앞에 보입니다.
     */
    fun drawFormation(renderer: Renderer2D, sprites: TacticsSprites, hidden: Slot?, time: Float, offsetX: Float) {
        val allTypes = cooldownMultiplier() < 1f
        for (row in 0 until Layout.BOARD_ROWS) for (column in 0 until Layout.BOARD_COLUMNS) {
            val color = if (column == Layout.BOARD_COLUMNS - 1) Palette.FORMATION_CELL_FRONT else Palette.FORMATION_CELL
            renderer.drawRect(Vec2(Layout.formationX(column) + offsetX, Layout.feetY(row)),
                Vec2(Layout.FORMATION_CELL_WIDTH, Layout.FORMATION_CELL_HEIGHT), color)
        }
        for (row in 0 until Layout.BOARD_ROWS) for (column in 0 until Layout.BOARD_COLUMNS) {
            val index = row * Layout.BOARD_COLUMNS + column
            val unit = board[index] ?: continue
            if (hidden == Slot(onBoard = true, index = index)) continue
            val x = Layout.formationX(column) + offsetX
            val feet = Layout.feetY(row)
            val height = Layout.FIGHTER_HEIGHT * Battle.levelScale(unit.level)
            // 시너지가 켜진 유닛은 발밑에 유닛 색 띠를 깔아 줍니다.
            if (allTypes || damageBonus(unit.spec) > 0f) {
                renderer.drawRect(Vec2(x, feet), Vec2(Layout.FORMATION_CELL_WIDTH * 0.8f, 0.012f), unit.spec.color)
            }
            if (unit === mergeFlashUnit && mergeFlashLeft > 0f) {
                renderer.outlineRect(x, feet + height / 2f, Layout.FIGHTER_WIDTH * 0.7f, height, 0.01f, Palette.GOLD)
            }
            Icons.drawUnit(renderer, sprites, unit.spec, unit.level, x, feet + height / 2f, Layout.FIGHTER_WIDTH, time)
            Icons.drawLevelPips(renderer, unit.level, x, feet + height * 0.92f, Layout.FIGHTER_WIDTH)
        }
    }
}
