package kr.ac.lecture.mobilegame.game.tactics

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * 밸런스 확인용: 단순한 봇이 실제 룰렛·경제·전투 규칙으로 한 판을 끝까지 둡니다.
 * 봇 규칙: 돈이 있으면 계속 돌리고, 라운드마다 한 줄 다시 돌리기를 아무 열에 쓰고,
 * 근접(행동대장·보디가드)은 앞 열, 나머지는 뒤 열부터 채웁니다.
 * 사람은 이 봇보다 잘 두므로, 봇 승률이 너무 높으면 쉬운 게임, 0이면 너무 어려운 게임입니다.
 */
class BalanceSimulationTest {
    private var battleSeconds = 0f
    private var battleRounds = 0

    private class GameResult(val roundReached: Int, val won: Boolean, val hpLeft: Int = 0)

    private fun playOneGame(seed: Int): GameResult {
        val random = Random(seed)
        val roulette = Roulette(random)
        val army = Army()
        val battle = Battle(sprites = null, sfx = Sfx(null))
        var gold = Economy.START_GOLD
        var baseHp = Economy.BASE_HP

        for (round in Rounds.ALL.indices) {
            // 준비: 한 줄 다시 돌리기 1회 + 돈이 있는 만큼 돌리기
            spinUntilStopped(roulette, nudgeColumn = random.nextInt(3), army) { gold += it }
            while (gold >= Economy.SPIN_COST) {
                gold -= Economy.SPIN_COST
                spinUntilStopped(roulette, nudgeColumn = -1, army) { gold += it }
            }
            placeBenchUnits(army)

            // 전투
            battle.start(round, army)
            var elapsed = 0f
            while (!battle.isFinished && elapsed < 300f) {
                baseHp -= battle.update(STEP, battle.focusX().coerceAtLeast(0f))
                gold += battle.takeGold()
                elapsed += STEP
            }
            battle.clear()
            battleSeconds += elapsed
            battleRounds += 1
            if (baseHp <= 0) return GameResult(round + 1, won = false)
            val interest = (gold / Economy.INTEREST_STEP).coerceAtMost(Economy.MAX_INTEREST)
            gold += Economy.ROUND_BASE_INCOME + interest + if (Rounds.ALL[round].boss) Economy.STAGE_CLEAR_BONUS else 0
        }
        return GameResult(Rounds.ALL.size, won = true, hpLeft = baseHp)
    }

    /** 룰렛을 끝까지 돌리고 보상을 받습니다. 대기열이 꽉 차면 판매 가격만큼 돈(onGold)으로 받습니다. */
    private fun spinUntilStopped(roulette: Roulette, nudgeColumn: Int, army: Army, onGold: (Int) -> Unit) {
        if (nudgeColumn >= 0) roulette.startNudge(nudgeColumn) else roulette.startSpin()
        while (!roulette.update(STEP)) Unit
        val result = roulette.evaluate()
        val rewards = mutableListOf<Pair<UnitSpec, Int>>()
        result.centerUnit?.let { rewards += it to 1 }
        for (unit in result.lineUnits) rewards += unit to Economy.LINE_UNIT_LEVEL
        for ((unit, level) in rewards) {
            if (!army.add(unit, level)) onGold(Units.SELL_GOLD[level - 1])
        }
        placeBenchUnits(army) // 대기열을 비워야 다음 보상을 받을 수 있습니다.
    }

    private fun placeBenchUnits(army: Army) {
        for (i in army.bench.indices) {
            val unit = army.bench[i] ?: continue
            val melee = unit.spec.stats.projectileSpeed == 0f && unit.spec.stats.healAmount == 0f
            val columns = if (melee) listOf(4, 3, 2, 1, 0) else listOf(2, 1, 0, 3, 4)
            val slot = freeBoardSlot(army, columns) ?: continue
            army.swap(Slot(onBoard = false, index = i), slot)
        }
    }

    private fun freeBoardSlot(army: Army, columns: List<Int>): Slot? {
        for (column in columns) for (row in 0 until Layout.BOARD_ROWS) {
            val index = row * Layout.BOARD_COLUMNS + column
            if (army.board[index] == null) return Slot(onBoard = true, index = index)
        }
        return null
    }

    @Test fun botResultsStayInAReasonableRange() {
        val results = (1..GAMES).map { playOneGame(it) }
        val wins = results.count { it.won }
        val average = results.map { it.roundReached }.average()
        val byRound = results.groupingBy { it.roundReached }.eachCount().toSortedMap()
        val hpLeft = results.filter { it.won }.map { it.hpLeft }.average()
        println("bot games=$GAMES wins=$wins averageRound=${"%.1f".format(average)} winnerHpLeft=${"%.1f".format(hpLeft)} battleSec=${"%.1f".format(battleSeconds / battleRounds)} reached=$byRound")
        // 봇이 가끔은 이겨야 하고(깰 수 있는 게임), 항상 이기면 안 됩니다(너무 쉬운 게임).
        assertTrue("too hard: wins=$wins", wins > 0)
        assertTrue("too easy: wins=$wins", wins < GAMES)
    }

    private companion object {
        const val GAMES = 200
        const val STEP = 1f / 30f
    }
}
