package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.AABBCollisionComponent
import kr.ac.lecture.mobilegame.foundation.core.GameObject
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D

/**
 * 총알이나 물약 병입니다. 슈팅 샘플의 Bullet과 달리 목표 캐릭터를 따라갑니다.
 * ObjectPool로 재사용하므로 생성자 대신 launch()에서 값을 채웁니다. 좌표는 월드 좌표입니다.
 */
class Shot : GameObject(Vec2(), Vec2(0.04f, 0.04f * Layout.ASPECT)) {
    var target: Fighter? = null
        private set
    var damage = 0f
        private set
    var splashRadius = 0f
        private set
    var isFlask = false
        private set
    /** 쏜 캐릭터(처형·관통·중독 특성 확인용). */
    var shooter: Fighter? = null
        private set
    var isCrit = false
        private set
    private var speed = 0f
    private var spin = 0f
    private var tint: Color = Palette.WHITE

    init {
        collision = AABBCollisionComponent(transform, size.copy())
    }

    fun launch(x: Float, y: Float, shooter: Fighter, target: Fighter, damage: Float, isCrit: Boolean, tint: Color) {
        val stats = shooter.stats
        this.shooter = shooter
        this.isCrit = isCrit
        position.x = x
        position.y = y
        this.target = target
        this.damage = damage
        this.speed = stats.projectileSpeed
        this.splashRadius = stats.splashRadius
        this.tint = tint
        isFlask = splashRadius > 0f
        spin = 0f
        active = true
    }

    /** 풀에 돌려보내기 전에 캐릭터 참조를 지웁니다. */
    fun clear() {
        target = null
        shooter = null
        active = false
    }

    override fun update(deltaTime: Float) {
        val goal = target
        if (goal == null || !goal.isAlive) {
            active = false
            return
        }
        // 화면에서 보이는 방향으로 날아가도록 세로 차이를 가로 단위로 바꿔 계산합니다.
        val dx = goal.position.x - position.x
        val dy = (goal.position.y - position.y) / Layout.ASPECT
        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
        if (distance < 0.0001f) return
        val step = (speed * deltaTime).coerceAtMost(distance)
        position.x += dx / distance * step
        position.y += dy / distance * step * Layout.ASPECT
        spin += deltaTime * 720f
    }

    fun drawAt(renderer: Renderer2D, cameraX: Float) {
        val screen = Vec2(position.x - cameraX, position.y)
        if (isFlask) {
            renderer.drawRect(screen, Vec2(0.025f, 0.035f * Layout.ASPECT), FLASK, rotation = spin)
        } else {
            // 총알은 가늘고 긴 예광탄으로 그립니다.
            val length = if (isCrit) 0.07f else 0.045f
            renderer.drawRect(screen, Vec2(length, if (isCrit) 0.01f else 0.006f), tint)
            renderer.drawRect(screen, Vec2(0.02f, 0.004f), Palette.WHITE)
        }
    }

    private companion object {
        val FLASK = Color(0.35f, 0.9f, 0.45f)
    }
}
