package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kotlin.random.Random

/**
 * 전투 화면 뒤의 밤거리 배경입니다. 먼 건물은 천천히, 가까운 건물과 길은 빠르게 움직여서(패럴랙스)
 * 카메라가 이동할 때 깊이감이 생깁니다. 비는 화면 좌표로 계속 내립니다.
 */
class Backdrop(private val sprites: TacticsSprites) {
    /** 지금 스테이지 번호(0..2). 스테이지마다 하늘·건물·길 그림이 바뀝니다. */
    var stage = 0

    private val rainX = FloatArray(RAIN_COUNT) { Random.nextFloat() * 2f - 1f }
    private val rainY = FloatArray(RAIN_COUNT) { Random.nextFloat() * VIEW_HEIGHT + Layout.VIEW_BOTTOM }

    fun update(deltaTime: Float) {
        for (i in 0 until RAIN_COUNT) {
            rainY[i] -= RAIN_SPEED * deltaTime
            rainX[i] -= RAIN_SPEED * 0.15f * deltaTime
            if (rainY[i] < Layout.VIEW_BOTTOM) {
                rainY[i] += VIEW_HEIGHT
                rainX[i] = Random.nextFloat() * 2.2f - 1f
            }
        }
    }

    fun drawBack(renderer: Renderer2D, cameraX: Float) {
        val set = sprites.stages[stage]
        val skyHeight = Layout.VIEW_TOP - Layout.GROUND_TOP + 0.05f
        renderer.drawSprite(set.sky, Vec2(0f, Layout.VIEW_TOP - skyHeight / 2f), Vec2(2f, skyHeight))
        drawLayer(renderer, set.far, width = 2.0f, bottom = Layout.GROUND_TOP + 0.04f, scroll = cameraX * 0.25f)
        drawLayer(renderer, set.near, width = 2.0f, bottom = Layout.GROUND_TOP, scroll = cameraX * 0.55f)
        val streetHeight = Layout.GROUND_TOP - Layout.VIEW_BOTTOM
        val streetWidth = streetHeight / heightFor(set.street, 1f)
        drawLayer(renderer, set.street, width = streetWidth, bottom = Layout.VIEW_BOTTOM, scroll = cameraX)
        // 은신처(지켜야 할 곳)는 월드 좌표에 고정되어 있어 카메라와 같이 움직입니다.
        val hideoutWidth = 0.3f
        val hideoutHeight = heightFor(sprites.hideout, hideoutWidth)
        renderer.drawSprite(sprites.hideout, Vec2(Layout.HIDEOUT_X - cameraX, Layout.GROUND_TOP + hideoutHeight / 2f - 0.02f),
            Vec2(hideoutWidth, hideoutHeight))
    }

    /** 비는 캐릭터 위에 그립니다. */
    fun drawRain(renderer: Renderer2D) {
        for (i in 0 until RAIN_COUNT) {
            renderer.drawRect(Vec2(rainX[i], rainY[i]), Vec2(0.004f, 0.035f), RAIN, rotation = -8f)
        }
    }

    /** 가로로 이어 붙일 수 있는 그림을 화면 폭만큼 반복해서 그립니다. */
    private fun drawLayer(renderer: Renderer2D, region: SpriteRegion, width: Float, bottom: Float, scroll: Float) {
        val height = heightFor(region, width)
        val offset = ((scroll % width) + width) % width
        var x = -1f - offset + width / 2f
        while (x - width / 2f < 1f) {
            renderer.drawSprite(region, Vec2(x, bottom + height / 2f), Vec2(width + 0.002f, height))
            x += width
        }
    }

    private companion object {
        const val RAIN_COUNT = 70
        const val RAIN_SPEED = 1.6f
        const val VIEW_HEIGHT = Layout.VIEW_TOP - Layout.VIEW_BOTTOM
        val RAIN = Color(0.7f, 0.75f, 0.95f, 0.28f)
    }
}
