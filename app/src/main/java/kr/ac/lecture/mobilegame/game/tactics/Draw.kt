package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.Aabb
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion

/** 그림이 아닌 사각형으로 그리는 것들의 색입니다. */
object Palette {
    val BACKGROUND = Color(0.05f, 0.045f, 0.06f)
    val FORMATION_CELL = Color(1f, 1f, 1f, 0.10f)
    val FORMATION_CELL_FRONT = Color(1f, 0.85f, 0.4f, 0.16f)
    val GOLD = Color(1.00f, 0.82f, 0.30f)
    val CASH = Color(0.55f, 0.85f, 0.55f)
    val DISABLED = Color(0.28f, 0.26f, 0.28f)
    val WHITE = Color(1f, 1f, 1f)
    val HP_BACK = Color(0.20f, 0.04f, 0.05f)
    val HP_FRONT = Color(0.40f, 0.95f, 0.45f)
    val HP_ENEMY = Color(0.95f, 0.30f, 0.30f)
    val ENEMY_TRACER = Color(1f, 0.45f, 0.35f)
}

/** 테두리만 그립니다. thickness는 가로 단위이고 세로 두께는 ASPECT로 맞춥니다. */
fun Renderer2D.outlineRect(centerX: Float, centerY: Float, width: Float, height: Float, thickness: Float, color: Color) {
    val ty = thickness * Layout.ASPECT
    drawRect(Vec2(centerX, centerY + height / 2f - ty / 2f), Vec2(width, ty), color)
    drawRect(Vec2(centerX, centerY - height / 2f + ty / 2f), Vec2(width, ty), color)
    drawRect(Vec2(centerX - width / 2f + thickness / 2f, centerY), Vec2(thickness, height), color)
    drawRect(Vec2(centerX + width / 2f - thickness / 2f, centerY), Vec2(thickness, height), color)
}

/** 그림을 사각형 영역(box)에 꽉 채워 그립니다(HUD 판, 버튼, 룰렛 틀 등). */
fun Renderer2D.drawBox(sprite: SpriteRegion, box: Aabb, tint: Color) {
    val center = Vec2((box.left + box.right) / 2f, (box.minY + box.maxY) / 2f)
    drawSprite(sprite, center, Vec2(box.right - box.left, box.maxY - box.minY), tint = tint)
}

/** 여러 화면에서 같이 쓰는 그림 그리기 함수들입니다. */
object Icons {
    /**
     * 영웅의 대기 애니메이션을 그립니다. time(초)에 따라 4프레임을 0.22초씩 돌립니다.
     * level은 그림 크기에만 씁니다(레벨이 높을수록 조금 크게).
     */
    fun drawUnit(renderer: Renderer2D, sprites: TacticsSprites, unit: UnitSpec, level: Int,
                 x: Float, y: Float, width: Float, time: Float) {
        val frames = sprites.units[unit.id].idle
        val frame = frames[(time / 0.22f).toInt() % frames.size]
        val w = if (level > 0) width * Battle.levelScale(level) else width
        renderer.drawSprite(frame, Vec2(x, y), Vec2(w, heightFor(frame, w)))
    }

    /** 영웅의 특징 아이콘(너클·리볼버·저격총·방패·물약). 룰렛 심볼로도 씁니다. */
    fun drawTraitIcon(renderer: Renderer2D, sprites: TacticsSprites, unit: UnitSpec, x: Float, y: Float, width: Float) {
        val icon = sprites.ui.traitIcons[unit.id]
        renderer.drawSprite(icon, Vec2(x, y), Vec2(width, heightFor(icon, width)))
    }

    fun drawCash(renderer: Renderer2D, sprites: TacticsSprites, x: Float, y: Float, width: Float) {
        renderer.drawSprite(sprites.cash, Vec2(x, y), Vec2(width, heightFor(sprites.cash, width)))
    }

    /** 레벨만큼 노란 점을 가로로 찍습니다. */
    fun drawLevelPips(renderer: Renderer2D, level: Int, x: Float, y: Float, width: Float) {
        val pip = width * 0.11f
        val startX = x - (level - 1) * pip * 0.75f
        for (i in 0 until level) {
            renderer.drawRect(Vec2(startX + i * pip * 1.5f, y), Vec2(pip, pip * Layout.ASPECT), Palette.GOLD)
        }
    }
}
