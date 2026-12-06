package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.input.InputSnapshot
import kr.ac.lecture.mobilegame.foundation.scene.Scene

/** 장면이 바뀐 직후에는 이전 장면에서 누르던 손가락을 무시하려고 잠깐 입력을 막습니다. */
private const val INPUT_LOCK_SECONDS = 0.4f

/** 타이틀: 비 내리는 밤거리 + 해결사 5명 대기 동작 + 3×3 룰렛 장식. 아무 데나 탭하면 시작합니다. */
class TitleScene(private val router: GameRouter, private val sprites: TacticsSprites) : Scene {
    private val touch = TouchTracker()
    private val roulette = Roulette()
    private val backdrop = Backdrop(sprites)
    private var lockLeft = INPUT_LOCK_SECONDS
    private var time = 0f
    private var spinElapsed = 0f

    override fun update(deltaTime: Float, input: InputSnapshot) {
        touch.update(input)
        time += deltaTime
        lockLeft -= deltaTime
        spinElapsed += deltaTime
        backdrop.update(deltaTime)
        roulette.update(deltaTime)
        if (spinElapsed > 2f) {
            spinElapsed = 0f
            roulette.startSpin()
        }
        if (lockLeft <= 0f && touch.pressed) router.startGame()
    }

    override fun draw(renderer: Renderer2D) {
        renderer.drawRect(Vec2(0f, 0f), Vec2(2f, 2f), Palette.BACKGROUND)
        // 스테이지 배경 3개를 6초마다 바꿔 가며 천천히 흘려 보냅니다.
        backdrop.stage = (time / 6f).toInt() % Stages.ALL.size
        backdrop.drawBack(renderer, cameraX = time * 0.08f)
        // 해결사 5명이 길 위에 나란히 섭니다.
        for (i in Units.ALL.indices) {
            val x = -0.68f + i * 0.34f
            val y = Layout.feetY(2) + Layout.FIGHTER_HEIGHT * 0.65f
            Icons.drawUnit(renderer, sprites, Units.ALL[i], 0, x, y, Layout.FIGHTER_WIDTH * 1.3f, time + i * 0.3f)
        }
        backdrop.drawRain(renderer)
        renderer.drawRect(Vec2(0f, 0.72f), Vec2(2f, 0.3f), Color(0f, 0f, 0f, 0.45f))
        renderer.drawText(sprites.text.title, 0f, 0.75f)
        renderer.drawText(sprites.text.subtitle, 0f, 0.63f)
        renderer.drawRect(Vec2(0f, -0.66f), Vec2(2f, 0.68f), Palette.BACKGROUND)
        // 장식용 슬롯머신
        val frameY = -0.62f
        renderer.drawSprite(sprites.ui.slotFrame, Vec2(0f, frameY), Vec2(0.86f, 0.47f))
        for (row in 0..2) for (column in 0..2) {
            val x = (column - 1) * (Layout.ROULETTE_CELL_WIDTH + 0.02f)
            val y = frameY - (row - 1) * (Layout.ROULETTE_CELL_HEIGHT + 0.012f)
            Icons.drawTraitIcon(renderer, sprites, roulette.cells[row * 3 + column].unit, x, y, Layout.ROULETTE_CELL_WIDTH * 0.72f)
        }
        // "화면을 탭하여 시작" 깜빡임
        val alpha = 0.35f + 0.65f * ((kotlin.math.sin(time * 4f) + 1f) / 2f)
        renderer.drawText(sprites.text.tapStart, 0f, -0.93f, tint = Color(1f, 1f, 1f, alpha))
    }
}

/** 결과: 승리는 초록, 패배는 빨강 배경. 도달한 라운드 숫자를 크게 보여 주고, 탭하면 타이틀로. */
class ResultScene(
    private val router: GameRouter,
    private val sprites: TacticsSprites,
    private val won: Boolean,
    private val round: Int,
) : Scene {
    private val touch = TouchTracker()
    private val numbers = NumberDrawer(sprites.digits)
    private var lockLeft = INPUT_LOCK_SECONDS * 2f
    private var time = 0f

    override fun update(deltaTime: Float, input: InputSnapshot) {
        touch.update(input)
        time += deltaTime
        lockLeft -= deltaTime
        if (lockLeft <= 0f && touch.pressed) router.showTitle()
    }

    override fun draw(renderer: Renderer2D) {
        renderer.drawRect(Vec2(0f, 0f), Vec2(2f, 2f), if (won) WIN_BACKGROUND else LOSE_BACKGROUND)
        // 이기면 보스가, 지면 우리 행동대장이 쓰러져 있습니다.
        val frames = if (won) sprites.enemies[Enemies.BOSS_CHIEF.id].dead else sprites.units[Units.ENFORCER.id].dead
        val frame = frames[(time / 0.15f).toInt().coerceAtMost(2)]
        renderer.drawSprite(frame, Vec2(0f, 0.45f), Vec2(0.6f, heightFor(frame, 0.6f)), flipX = won)
        renderer.drawText(if (won) sprites.text.win else sprites.text.lose, 0f, 0.15f)
        numbers.draw(renderer, round, 0f, -0.02f, 0.16f)
        // 15칸 진행 막대: 도달한 라운드까지 채웁니다.
        val total = Rounds.ALL.size
        val step = 0.11f
        val startX = -step * (total - 1) / 2f
        for (i in 0 until total) {
            val color = if (i < round) Palette.WHITE else Color(0f, 0f, 0f, 0.3f)
            renderer.drawRect(Vec2(startX + i * step, -0.18f), Vec2(0.08f, 0.08f * Layout.ASPECT), color)
        }
        renderer.drawText(sprites.text.closeHint, 0f, -0.3f, tint = Color(1f, 1f, 1f, 0.6f + 0.4f * kotlin.math.sin(time * 4f)))
    }

    private companion object {
        val WIN_BACKGROUND = Color(0.10f, 0.32f, 0.18f)
        val LOSE_BACKGROUND = Color(0.35f, 0.07f, 0.09f)
    }
}
