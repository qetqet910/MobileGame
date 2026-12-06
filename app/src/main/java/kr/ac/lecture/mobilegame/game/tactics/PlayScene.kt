package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.Aabb
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.debug.debugPrint
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kr.ac.lecture.mobilegame.foundation.input.InputSnapshot
import kr.ac.lecture.mobilegame.foundation.scene.Scene
import kotlin.math.abs

/**
 * 한 판 전체입니다. 3스테이지 × 5라운드. 라운드마다 준비(룰렛·배치) → 전투를 반복합니다.
 * - 준비: 카메라는 우리 진영. SPIN으로 룰렛을 돌리고, 유닛을 끌어서 땅 위 격자에 놓습니다.
 *         룰렛 판 위에 끌어 놓으면 판매. 룰렛 한 열을 아래로 밀면 그 열만 다시 돌립니다(라운드당 1회).
 *         유닛이나 룰렛 칸을 짧게 탭하면 승급 지도가 열립니다.
 * - 전투: FIGHT를 누르거나 준비 시간이 끝나면 시작. 카메라가 전선을 따라갑니다.
 */
class PlayScene(
    private val router: GameRouter,
    private val sprites: TacticsSprites,
    private val sfx: Sfx,
) : Scene {
    private enum class Phase { PREPARE, BATTLE }

    private val touch = TouchTracker()
    private val roulette = Roulette()
    private val army = Army()
    private val battle = Battle(sprites, sfx)
    private val backdrop = Backdrop(sprites)
    private val numbers = NumberDrawer(sprites.digits)
    private val promotionPanel = PromotionPanel(sprites)

    private var phase = Phase.PREPARE
    private var roundIndex = 0
    private var gold = Economy.START_GOLD
    private var baseHp = Economy.BASE_HP
    private var prepareLeft = Economy.PREPARE_SECONDS
    private var nudgesLeft = Roulette3x3.NUDGES_PER_ROUND
    private var cameraX = 0f
    private var time = 0f
    private var denyFlashLeft = 0f
    private var hurtFlashLeft = 0f
    private var promotionsHeard = 0

    // 터치: 누른 위치, 끌고 있는 유닛 칸, 밀고 있는 룰렛 열
    private var pressX = 0f
    private var pressY = 0f
    private var dragFrom: Slot? = null
    private var swipeColumn = -1

    // 화면 가운데 띠 문구(스테이지 이름 / 보스 이름). subtitle은 없을 수도 있습니다.
    private var bannerLeft = 0f
    private var bannerTitle: SpriteRegion = sprites.text.stageNames[0]
    private var bannerSubtitle: SpriteRegion? = null

    init {
        showRoundBanner()
    }

    override fun update(deltaTime: Float, input: InputSnapshot) {
        time += deltaTime
        touch.update(input)
        sfx.update(deltaTime)
        army.update(deltaTime)
        backdrop.update(deltaTime)
        battle.updateEffects(deltaTime)
        if (roulette.update(deltaTime)) applySpinResult(roulette.evaluate())
        if (roulette.columnsStoppedThisFrame > 0) sfx.spin()
        if (army.promotions > promotionsHeard) {
            promotionsHeard = army.promotions
            sfx.promote()
        }
        denyFlashLeft -= deltaTime
        hurtFlashLeft -= deltaTime
        bannerLeft -= deltaTime

        if (phase == Phase.PREPARE) updatePrepare(deltaTime) else updateBattle(deltaTime)
        moveCamera(deltaTime)
    }

    /** 준비 중에는 0(우리 진영)으로, 전투 중에는 전선 쪽으로 부드럽게 따라갑니다. */
    private fun moveCamera(deltaTime: Float) {
        val goal = if (phase == Phase.BATTLE) battle.focusX().coerceAtLeast(0f) else 0f
        cameraX += (goal - cameraX) * (deltaTime * CAMERA_FOLLOW_SPEED).coerceAtMost(1f)
    }

    private fun showBanner(title: SpriteRegion, subtitle: SpriteRegion?) {
        bannerTitle = title
        bannerSubtitle = subtitle
        bannerLeft = BANNER_SECONDS
    }

    /** 스테이지 첫 라운드면 스테이지 이름, 보스 라운드면 보스 이름을 띄웁니다. */
    private fun showRoundBanner() {
        val stage = Rounds.stageOf(roundIndex).index
        backdrop.stage = stage
        if (Rounds.ALL[roundIndex].boss) {
            showBanner(sprites.text.bossNames[stage], sprites.text.bossDescriptions[stage])
        } else if (roundIndex % Stages.ROUNDS_PER_STAGE == 0) {
            showBanner(sprites.text.stageNames[stage], null)
        }
    }

    // ---------- 준비 단계 ----------

    private fun updatePrepare(deltaTime: Float) {
        if (!promotionPanel.isOpen) prepareLeft -= deltaTime
        if (touch.pressed) onPress()
        if (touch.released) onRelease()
        if (prepareLeft <= 0f && !roulette.isSpinning) startBattle()
    }

    private fun onPress() {
        if (promotionPanel.isOpen) {
            promotionPanel.close()
            return
        }
        val x = touch.x
        val y = touch.y
        pressX = x
        pressY = y
        dragFrom = findUnitSlot(x, y)
        if (dragFrom != null) return
        val column = roulette.columnAt(x, y)
        if (column != null) swipeColumn = column
        else if (Layout.SPIN_BUTTON.contains(x, y)) trySpin()
        else if (Layout.FIGHT_BUTTON.contains(x, y) && !roulette.isSpinning) startBattle()
    }

    /** 손가락 아래에 유닛이 있는 칸. 격자는 카메라가 우리 진영으로 돌아왔을 때만 만질 수 있습니다. */
    private fun findUnitSlot(x: Float, y: Float): Slot? {
        if (cameraX < 0.05f) {
            for (slot in Layout.boardSlotsUnder(x, y)) {
                if (army.unitAt(slot) != null) return slot
            }
        }
        val benchSlot = Layout.benchSlotAt(x, y) ?: return null
        return if (army.unitAt(benchSlot) != null) benchSlot else null
    }

    /** 손가락을 뗐을 때: 유닛을 끌고 있었으면 놓기, 룰렛 열을 누르고 있었으면 밀기/탭 처리. */
    private fun onRelease() {
        val from = dragFrom
        if (from != null) {
            dragFrom = null
            releaseUnit(from)
        } else if (swipeColumn >= 0) {
            val column = swipeColumn
            swipeColumn = -1
            releaseRouletteColumn(column)
        }
    }

    /** 누른 자리에서 거의 안 움직이고 뗐으면 "탭"입니다. */
    private fun isTap(): Boolean {
        return abs(touch.x - pressX) < TAP_DISTANCE && abs(touch.y - pressY) < TAP_DISTANCE
    }

    private fun releaseUnit(from: Slot) {
        val unit = army.unitAt(from) ?: return
        if (isTap()) {
            promotionPanel.open(unit.spec, unit.level)
        } else if (Layout.ROULETTE_FRAME.contains(touch.x, touch.y)) {
            gold += army.sell(from) // 룰렛 판 위에 놓으면 판매
            sfx.coin()
        } else {
            val to = Layout.dropSlotAt(touch.x, touch.y) // 칸 밖에 놓으면 제자리로
            if (to != null && to != from) army.swap(from, to)
        }
    }

    private fun releaseRouletteColumn(column: Int) {
        val movedY = touch.y - pressY
        if (movedY < -NUDGE_SWIPE_DISTANCE) {
            tryNudge(column) // 아래로 밀었으면 그 열만 다시 돌립니다.
        } else if (isTap()) {
            val symbol = roulette.cells[roulette.rowAt(pressY) * 3 + column]
            promotionPanel.open(symbol.unit, 0)
        }
    }

    private fun trySpin() {
        if (roulette.isSpinning) return
        if (gold < Economy.SPIN_COST) {
            denyFlashLeft = DENY_FLASH_SECONDS
            return
        }
        gold -= Economy.SPIN_COST
        roulette.startSpin()
        sfx.spin()
    }

    private fun tryNudge(column: Int) {
        if (roulette.isSpinning || nudgesLeft <= 0) return
        nudgesLeft -= 1
        roulette.startNudge(column)
        sfx.nudge()
    }

    private fun applySpinResult(result: SpinResult) {
        val center = result.centerUnit
        if (center != null) gainUnit(center, 1)
        for (unit in result.lineUnits) gainUnit(unit, Economy.LINE_UNIT_LEVEL)
        if (result.lineUnits.isNotEmpty()) sfx.promote()
    }

    /** 대기열이 꽉 차서 못 받는 유닛은 판매 가격만큼 돈으로 바꿔 줍니다. */
    private fun gainUnit(unit: UnitSpec, level: Int) {
        if (!army.add(unit, level)) {
            gold += Units.SELL_GOLD[level - 1]
            sfx.coin()
        }
    }

    private fun startBattle() {
        dragFrom = null
        swipeColumn = -1
        promotionPanel.close()
        battle.start(roundIndex, army)
        phase = Phase.BATTLE
    }

    // ---------- 전투 단계 ----------

    private fun updateBattle(deltaTime: Float) {
        if (touch.pressed) promotionPanel.close()
        val damage = battle.update(deltaTime, cameraX)
        gold += battle.takeGold()
        if (battle.takeBossAppeared()) {
            showBanner(sprites.text.bossNames[Rounds.stageOf(roundIndex).index], null)
            sfx.boss()
        }
        if (damage > 0) {
            baseHp -= damage
            hurtFlashLeft = HURT_FLASH_SECONDS
            sfx.hit()
        }
        if (baseHp <= 0) {
            debugPrint("LOSE round=${roundIndex + 1} gold=$gold", display = false)
            router.showResult(won = false, round = roundIndex + 1)
            return
        }
        if (battle.isFinished) finishRound()
    }

    private fun finishRound() {
        battle.clear()
        val interest = (gold / Economy.INTEREST_STEP).coerceAtMost(Economy.MAX_INTEREST)
        val bossBonus = if (Rounds.ALL[roundIndex].boss) Economy.STAGE_CLEAR_BONUS else 0
        gold += Economy.ROUND_BASE_INCOME + interest + bossBonus
        sfx.coin()
        // 밸런스 조정용 기록입니다. Logcat에서 "round=" 으로 찾아보세요.
        debugPrint("round=${roundIndex + 1} kills=${battle.kills} gold=$gold baseHp=$baseHp", display = false)
        roundIndex += 1
        if (roundIndex >= Rounds.ALL.size) {
            router.showResult(won = true, round = Rounds.ALL.size)
            return
        }
        prepareLeft = Economy.PREPARE_SECONDS
        nudgesLeft = Roulette3x3.NUDGES_PER_ROUND
        phase = Phase.PREPARE
        showRoundBanner()
    }

    // ---------- 그리기 ----------

    override fun draw(renderer: Renderer2D) {
        renderer.drawRect(Vec2(0f, 0f), Vec2(2f, 2f), Palette.BACKGROUND)
        backdrop.drawBack(renderer, cameraX)
        if (phase == Phase.PREPARE) {
            // 카메라가 돌아오는 동안 격자도 배경과 같이 밀려 들어옵니다.
            army.drawFormation(renderer, sprites, dragFrom, time, -cameraX)
        }
        battle.draw(renderer, cameraX)
        backdrop.drawRain(renderer)
        if (hurtFlashLeft > 0f) {
            renderer.drawRect(Vec2(0f, (Layout.VIEW_TOP + Layout.VIEW_BOTTOM) / 2f),
                Vec2(2f, Layout.VIEW_TOP - Layout.VIEW_BOTTOM), HURT_FLASH)
        }
        drawBanner(renderer)
        if (phase == Phase.PREPARE && nudgesLeft > 0 && roundIndex < NUDGE_HINT_ROUNDS) {
            renderer.drawText(sprites.text.nudgeHint, 0f, Layout.VIEW_BOTTOM + 0.025f)
        }
        renderer.drawBox(sprites.ui.hud, HUD_PANEL, Palette.WHITE)
        renderer.drawBox(sprites.ui.bottom, BOTTOM_PANEL, Palette.WHITE)
        army.drawBench(renderer, sprites, dragFrom, time)
        roulette.draw(renderer, sprites, time, dragFrom != null, phase == Phase.PREPARE && nudgesLeft > 0)
        drawButtons(renderer)
        drawHud(renderer)
        drawDraggedUnit(renderer)
        promotionPanel.draw(renderer, time)
    }

    /** 끌고 있는 유닛은 손가락 위치에 그립니다. 짧은 탭(아직 안 움직임)일 때는 그리지 않습니다. */
    private fun drawDraggedUnit(renderer: Renderer2D) {
        val from = dragFrom ?: return
        val unit = army.unitAt(from) ?: return
        if (isTap()) return
        Icons.drawUnit(renderer, sprites, unit.spec, unit.level, touch.x, touch.y, Layout.FIGHTER_WIDTH * 1.1f, time)
    }

    /** 전투 화면 가운데를 가로지르는 검은 띠 + 문구. 끝날 때 서서히 사라집니다. */
    private fun drawBanner(renderer: Renderer2D) {
        if (bannerLeft <= 0f) return
        val alpha = (bannerLeft / BANNER_FADE_SECONDS).coerceAtMost(1f)
        val tint = Color(1f, 1f, 1f, alpha)
        val y = 0.45f
        val subtitle = bannerSubtitle
        if (subtitle == null) {
            renderer.drawRect(Vec2(0f, y), Vec2(2f, 0.11f), Color(0f, 0f, 0f, 0.6f * alpha))
            renderer.drawText(bannerTitle, 0f, y, tint = tint)
        } else {
            renderer.drawRect(Vec2(0f, y), Vec2(2f, 0.16f), Color(0f, 0f, 0f, 0.6f * alpha))
            renderer.drawText(bannerTitle, 0f, y + 0.03f, tint = tint)
            renderer.drawText(subtitle, 0f, y - 0.045f, tint = tint)
        }
    }

    private fun drawButtons(renderer: Renderer2D) {
        val preparing = phase == Phase.PREPARE
        val canSpin = preparing && !roulette.isSpinning && gold >= Economy.SPIN_COST
        val spinTint = if (denyFlashLeft > 0f) DENY_TINT else if (canSpin) Palette.WHITE else DISABLED_TINT
        val spin = Layout.SPIN_BUTTON
        renderer.drawBox(sprites.ui.spinButton, spin, spinTint)
        // 버튼 안: 지폐 그림 + 한 번 돌리는 비용
        val spinY = (spin.minY + spin.maxY) / 2f
        Icons.drawCash(renderer, sprites, (spin.left + spin.right) / 2f - 0.13f, spinY, 0.2f)
        numbers.draw(renderer, Economy.SPIN_COST, (spin.left + spin.right) / 2f + 0.12f, spinY, 0.08f)

        val fight = Layout.FIGHT_BUTTON
        renderer.drawBox(sprites.ui.fightButton, fight, if (preparing) Palette.WHITE else DISABLED_TINT)
        // "싸움 시작" 아이콘: 히트맨이 총을 쏘는 그림
        val attack = sprites.units[Units.HITMAN.id].attack
        val frame = if (preparing) attack[(time / 0.12f).toInt() % attack.size] else attack[0]
        val center = Vec2((fight.left + fight.right) / 2f, (fight.minY + fight.maxY) / 2f)
        renderer.drawSprite(frame, center, Vec2(0.16f, heightFor(frame, 0.16f)))
    }

    private fun drawHud(renderer: Renderer2D) {
        drawNumbers(renderer)
        drawRoundPips(renderer)
        drawTimerBar(renderer)
    }

    /** 왼쪽: 돈 / 가운데: 라운드 번호 / 오른쪽: 은신처 체력 */
    private fun drawNumbers(renderer: Renderer2D) {
        Icons.drawCash(renderer, sprites, -0.84f, Layout.HUD_Y, 0.13f)
        numbers.draw(renderer, gold, -0.62f, Layout.HUD_Y, Layout.HUD_DIGIT_HEIGHT, Palette.CASH)
        numbers.draw(renderer, roundIndex + 1, 0f, Layout.HUD_Y, Layout.HUD_DIGIT_HEIGHT)
        renderer.drawSprite(sprites.heart, Vec2(0.5f, Layout.HUD_Y), Vec2(0.08f, heightFor(sprites.heart, 0.08f)))
        numbers.draw(renderer, baseHp.coerceAtLeast(0), 0.7f, Layout.HUD_Y, Layout.HUD_DIGIT_HEIGHT)
    }

    /** 라운드 진행 점: 스테이지마다 5개씩 묶고, 보스 라운드는 빨갛게 크게 */
    private fun drawRoundPips(renderer: Renderer2D) {
        val pipStep = 0.095f
        val stageGap = 0.06f
        val totalWidth = (Rounds.ALL.size - 1) * pipStep + (Stages.ALL.size - 1) * stageGap
        for (i in Rounds.ALL.indices) {
            val boss = Rounds.ALL[i].boss
            val x = -totalWidth / 2f + i * pipStep + (i / Stages.ROUNDS_PER_STAGE) * stageGap
            val size = if (boss) 0.045f else 0.028f
            val color = if (i < roundIndex) Palette.WHITE
                else if (i == roundIndex) Palette.GOLD
                else if (boss) BOSS_PIP
                else Palette.DISABLED
            renderer.drawRect(Vec2(x, Layout.ROUND_PIPS_Y), Vec2(size, size * Layout.ASPECT), color)
        }
    }

    /** 준비 남은 시간 막대 */
    private fun drawTimerBar(renderer: Renderer2D) {
        if (phase != Phase.PREPARE) return
        val ratio = (prepareLeft / Economy.PREPARE_SECONDS).coerceIn(0f, 1f)
        renderer.drawRect(Vec2(-1f + ratio, Layout.TIMER_BAR_Y), Vec2(2f * ratio, 0.008f), Palette.GOLD)
    }

    private companion object {
        const val CAMERA_FOLLOW_SPEED = 2.5f
        const val BANNER_SECONDS = 2.8f
        const val BANNER_FADE_SECONDS = 0.5f
        const val DENY_FLASH_SECONDS = 0.4f
        const val HURT_FLASH_SECONDS = 0.25f
        /** 룰렛 "밀기" 안내 문구를 보여 주는 앞쪽 라운드 수. */
        const val NUDGE_HINT_ROUNDS = 3
        /** 이보다 적게 움직이고 떼면 "탭"으로 봅니다. */
        const val TAP_DISTANCE = 0.03f
        /** 룰렛을 이만큼 아래로 밀면 한 줄 다시 돌리기. */
        const val NUDGE_SWIPE_DISTANCE = 0.06f
        val HURT_FLASH = Color(1f, 0f, 0f, 0.18f)
        val BOSS_PIP = Color(0.6f, 0.15f, 0.15f)
        val DISABLED_TINT = Color(0.45f, 0.45f, 0.48f)
        val DENY_TINT = Color(1f, 0.4f, 0.4f)
        val HUD_PANEL = Aabb(-1f, Layout.VIEW_TOP, 1f, 1f)
        val BOTTOM_PANEL = Aabb(-1f, -1f, 1f, Layout.VIEW_BOTTOM)
    }
}
