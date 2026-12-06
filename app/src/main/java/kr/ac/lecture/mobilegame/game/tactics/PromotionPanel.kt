package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D

/**
 * 승급 지도: 영웅 하나의 레벨 1 → 2 → 3 이름과 특성을 "사건 파일" 서류철 위에 보여 줍니다.
 * 유닛(대기열·격자)이나 룰렛 칸을 탭하면 열리고, 아무 데나 탭하면 닫힙니다.
 * 지금 가진 레벨은 금색 테두리, 아직 못 얻은 레벨은 어둡게 그립니다.
 */
class PromotionPanel(private val sprites: TacticsSprites) {
    private var unit: UnitSpec? = null
    private var currentLevel = 0

    val isOpen: Boolean get() = unit != null

    /** level = 0이면 "아직 없음"(룰렛 칸에서 연 경우)입니다. */
    fun open(spec: UnitSpec, level: Int) {
        unit = spec
        currentLevel = level
    }

    fun close() {
        unit = null
    }

    fun draw(renderer: Renderer2D, time: Float) {
        val spec = unit ?: return
        val text = sprites.text
        renderer.drawRect(Vec2(0f, 0f), Vec2(2f, 2f), DIM)
        val file = sprites.ui.caseFile
        renderer.drawSprite(file, Vec2(0f, PANEL_Y), Vec2(PANEL_WIDTH, heightFor(file, PANEL_WIDTH)))

        renderer.drawText(text.promoTitle, 0f, PANEL_Y + 0.66f)
        Icons.drawTraitIcon(renderer, sprites, spec, -0.3f, PANEL_Y + 0.66f, 0.1f)

        for (level in 1..Units.MAX_LEVEL) {
            val rowY = PANEL_Y + 0.42f - (level - 1) * ROW_STEP
            val owned = level <= currentLevel
            val reachable = currentLevel == 0 || level <= currentLevel + 1
            val tint = if (owned || currentLevel == 0) Palette.WHITE else if (reachable) HALF else LOCKED
            if (level == currentLevel) {
                renderer.outlineRect(0f, rowY, PANEL_WIDTH * 0.9f, ROW_STEP * 0.82f, 0.01f, Palette.GOLD)
            }
            // 왼쪽: 그 레벨의 모습(레벨이 높을수록 크게) + 레벨 점
            val frames = sprites.units[spec.id].idle
            val frame = frames[((time / 0.22f).toInt() + level) % frames.size]
            val spriteWidth = 0.26f * Battle.levelScale(level)
            renderer.drawSprite(frame, Vec2(-0.6f, rowY + 0.01f), Vec2(spriteWidth, heightFor(frame, spriteWidth)), tint = tint)
            Icons.drawLevelPips(renderer, level, -0.6f, rowY - ROW_STEP * 0.33f, 0.26f)
            // 오른쪽: 승급 이름 + 특성 설명
            renderer.drawText(text.heroNames[spec.id][level - 1], 0.12f, rowY + 0.05f, tint = tint)
            renderer.drawText(text.heroDescriptions[spec.id][level - 1], 0.12f, rowY - 0.04f, scale = 0.95f, tint = tint)
            // 레벨 사이: "×3 → 승급" 표시
            if (level < Units.MAX_LEVEL) {
                val arrowY = rowY - ROW_STEP / 2f
                val arrow = sprites.ui.arrow
                renderer.drawSprite(arrow, Vec2(-0.6f, arrowY), Vec2(0.05f, heightFor(arrow, 0.05f)))
                for (k in 0..2) Icons.drawTraitIcon(renderer, sprites, spec, -0.42f + k * 0.07f, arrowY, 0.06f)
            }
        }
        renderer.drawText(text.mergeHint, 0f, PANEL_Y - 0.62f)
        renderer.drawText(text.closeHint, 0f, PANEL_Y - 0.7f)
    }

    private companion object {
        const val PANEL_Y = 0.12f
        const val PANEL_WIDTH = 1.8f
        const val ROW_STEP = 0.36f
        val DIM = Color(0f, 0f, 0f, 0.65f)
        val HALF = Color(0.7f, 0.7f, 0.7f, 0.9f)
        val LOCKED = Color(0.4f, 0.4f, 0.45f, 0.8f)
    }
}
