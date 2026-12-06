package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.Aabb
import kotlin.math.abs

/** 보드·대기열 한 칸의 위치입니다. onBoard=false면 대기열 칸입니다. */
data class Slot(val onBoard: Boolean, val index: Int)

/**
 * 화면 배치 상수입니다. 좌표는 NDC(가운데 0, 위 +1, 아래 -1)이고 화면은 9:16으로 고정합니다.
 * 위에서부터: HUD → 가로뷰 전투 화면(땅 위에 5×4 배치 격자) → 대기열 → 룰렛과 버튼(엄지 쪽).
 *
 * 전투 화면만 "월드 좌표"를 씁니다. 월드 x에서 카메라 x를 빼면 화면 x가 됩니다.
 * 준비 단계에서는 카메라가 0(우리 진영)이고, 전투가 시작되면 전선을 따라 오른쪽으로 갑니다.
 */
object Layout {
    /** 가로/세로 비율. 화면에서 정사각형이 되려면 세로 크기 = 가로 크기 × ASPECT 입니다. */
    const val ASPECT = 9f / 16f

    // HUD
    const val HUD_Y = 0.955f
    const val HUD_DIGIT_HEIGHT = 0.045f
    const val ROUND_PIPS_Y = 0.908f
    const val TIMER_BAR_Y = 0.888f

    // 전투 화면
    const val VIEW_TOP = 0.88f
    const val VIEW_BOTTOM = -0.33f
    /** 인도(보도블록) 윗선. 건물 배경은 이 선 위에, 길은 아래에 그립니다. */
    const val GROUND_TOP = 0.0f

    // 5×4 배치 격자: 열 0이 맨 뒤(왼쪽), 열 4가 맨 앞(적 쪽). 행 0이 먼 줄(위), 행 3이 가까운 줄(아래).
    const val BOARD_COLUMNS = 5
    const val BOARD_ROWS = 4
    private const val FORMATION_BACK_X = -0.80f
    const val FORMATION_STEP_X = 0.19f
    private val LANE_FEET_Y = floatArrayOf(-0.05f, -0.12f, -0.19f, -0.26f)
    const val FORMATION_CELL_WIDTH = 0.17f
    const val FORMATION_CELL_HEIGHT = 0.05f

    /** 캐릭터 그림 크기. 시트 한 칸이 32×40픽셀이라 세로 = 가로 × (40/32) × ASPECT. */
    const val FIGHTER_WIDTH = 0.22f
    const val FIGHTER_HEIGHT = FIGHTER_WIDTH * (40f / 32f) * ASPECT

    /** 적이 이 x(월드)까지 오면 은신처에 도착해 체력을 깎습니다. */
    const val BASE_X = -1.02f
    const val HIDEOUT_X = -0.9f
    /** 적은 화면 오른쪽 끝에서 이만큼 더 바깥에서 나타납니다. */
    const val SPAWN_OFFSCREEN = 0.25f

    // 대기열(전투 화면 바로 아래 한 줄)
    const val BENCH_SIZE = 5
    const val BENCH_Y = -0.425f
    const val BENCH_CELL_WIDTH = 0.3f
    const val BENCH_CELL_HEIGHT = 0.16f

    // 룰렛 3×3 (왼쪽 아래)과 버튼(오른쪽 아래)
    const val ROULETTE_CELL_WIDTH = 0.25f
    const val ROULETTE_CELL_HEIGHT = ROULETTE_CELL_WIDTH * ASPECT
    private const val ROULETTE_CENTER_X = -0.5f
    private const val ROULETTE_CENTER_Y = -0.755f
    val ROULETTE_FRAME: Aabb = Aabb.fromCenter(ROULETTE_CENTER_X, ROULETTE_CENTER_Y, 0.86f, 0.47f)
    val SPIN_BUTTON: Aabb = Aabb.fromCenter(0.47f, -0.66f, 0.84f, 0.22f)
    val FIGHT_BUTTON: Aabb = Aabb.fromCenter(0.47f, -0.89f, 0.84f, 0.16f)

    fun formationX(column: Int) = FORMATION_BACK_X + column * FORMATION_STEP_X
    fun feetY(row: Int) = LANE_FEET_Y[row]
    fun benchX(index: Int) = -0.66f + index * 0.33f

    fun rouletteX(column: Int) = ROULETTE_CENTER_X + (column - 1) * (ROULETTE_CELL_WIDTH + 0.02f)
    fun rouletteY(row: Int) = ROULETTE_CENTER_Y - (row - 1) * (ROULETTE_CELL_HEIGHT + 0.012f)

    /**
     * 손가락 아래에 있을 수 있는 보드 칸들입니다. 가로뷰라 뒷줄 캐릭터의 몸이 앞줄과 겹치므로,
     * 앞줄(아래)부터 순서대로 돌려줍니다. 호출하는 쪽에서 유닛이 있는 첫 칸을 고릅니다.
     */
    fun boardSlotsUnder(x: Float, y: Float): List<Slot> {
        val result = mutableListOf<Slot>()
        for (row in BOARD_ROWS - 1 downTo 0) for (column in 0 until BOARD_COLUMNS) {
            val feet = feetY(row)
            if (abs(x - formationX(column)) <= FORMATION_STEP_X / 2f && y >= feet - 0.03f && y <= feet + FIGHTER_HEIGHT) {
                result += Slot(onBoard = true, index = row * BOARD_COLUMNS + column)
            }
        }
        return result
    }

    fun benchSlotAt(x: Float, y: Float): Slot? {
        for (index in 0 until BENCH_SIZE) {
            if (abs(x - benchX(index)) <= 0.165f && abs(y - BENCH_Y) <= BENCH_CELL_HEIGHT / 2f) {
                return Slot(onBoard = false, index = index)
            }
        }
        return null
    }

    /** 끌어 놓을 칸. 손가락이 캐릭터 가운데이므로 발 위치로 바꿔서 가장 가까운 줄·열을 찾습니다. */
    fun dropSlotAt(x: Float, y: Float): Slot? {
        val benchSlot = benchSlotAt(x, y)
        if (benchSlot != null) return benchSlot
        val feet = y - FIGHTER_HEIGHT / 2f
        val column = Math.round((x - FORMATION_BACK_X) / FORMATION_STEP_X)
        if (column !in 0 until BOARD_COLUMNS) return null
        if (feet > feetY(0) + 0.08f || feet < feetY(BOARD_ROWS - 1) - 0.08f) return null
        var row = 0
        for (r in 1 until BOARD_ROWS) {
            if (abs(feetY(r) - feet) < abs(feetY(row) - feet)) row = r
        }
        return Slot(onBoard = true, index = row * BOARD_COLUMNS + column)
    }
}

fun Aabb.contains(x: Float, y: Float): Boolean = x in left..right && y in minY..maxY
