package kr.ac.lecture.mobilegame.game.tactics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 그림·소리 없이(sprites = null, 효과음 없음) 전투만 돌려 보는 시뮬레이션입니다.
 * 보스 능력(광역 공격·부하 호출)과 승급 특성이 오류 없이 돌아가는지, 라운드가 끝나는지 확인합니다.
 */
class BattleSimulationTest {
    private fun armyOf(level: Int, columns: IntRange = 0 until Layout.BOARD_COLUMNS): Army {
        val army = Army()
        for (row in 0 until Layout.BOARD_ROWS) for (column in columns) {
            val unit = Units.ALL[(row + column) % Units.ALL.size]
            army.board[row * Layout.BOARD_COLUMNS + column] = BoardUnit(unit, level)
        }
        return army
    }

    /** 끝날 때까지(최대 maxSeconds) 돌리고 은신처가 받은 피해 합계를 돌려줍니다. */
    private fun simulate(roundIndex: Int, army: Army, maxSeconds: Float = 240f): Pair<Boolean, Int> {
        val battle = Battle(sprites = null, sfx = Sfx(null))
        battle.start(roundIndex, army)
        var damage = 0
        var elapsed = 0f
        val step = 1f / 60f
        while (elapsed < maxSeconds && !battle.isFinished) {
            damage += battle.update(step, cameraX = battle.focusX().coerceAtLeast(0f))
            elapsed += step
        }
        return battle.isFinished to damage
    }

    @Test fun everyRoundFinishesWithMaxedArmy() {
        for (round in Rounds.ALL.indices) {
            val (finished, damage) = simulate(round, armyOf(level = 3))
            assertTrue("round ${round + 1} should finish", finished)
            assertEquals("round ${round + 1} base damage", 0, damage)
        }
    }

    @Test fun emptyBoardLetsEnemiesReachTheHideout() {
        val (finished, damage) = simulate(0, Army())
        assertTrue(finished)
        assertEquals(Rounds.ALL[0].groups.sumOf { it.count * it.enemy.baseDamage }, damage)
    }

    @Test fun chiefBossSummonsCopsAndStillFinishes() {
        val bossRound = Rounds.ALL.lastIndex
        val (finished, _) = simulate(bossRound, armyOf(level = 2, columns = 2 until 5))
        assertTrue(finished)
    }

    @Test fun traitsGrowWithLevel() {
        assertEquals(emptySet<Trait>(), Units.HITMAN.traitsAt(1))
        assertEquals(setOf(Trait.DOUBLE_SHOT), Units.HITMAN.traitsAt(2))
        assertEquals(setOf(Trait.DOUBLE_SHOT, Trait.EXECUTE), Units.HITMAN.traitsAt(3))
    }

    @Test fun threeSameUnitsMergeIntoOnePromotion() {
        val army = Army()
        repeat(3) { army.add(Units.SNIPER, 1) }
        val units = army.bench.filterNotNull()
        assertEquals(1, units.size)
        assertEquals(2, units.first().level)
        assertEquals(1, army.promotions)
    }
}
