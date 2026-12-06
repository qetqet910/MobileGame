package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.collision.AABBCollisionComponent
import kr.ac.lecture.mobilegame.foundation.component.SpriteComponent
import kr.ac.lecture.mobilegame.foundation.core.GameObject
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Color
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.game.sprite.SpriteClip

/**
 * 전투 화면에서 싸우는 캐릭터 하나입니다. 우리 유닛과 적이 같은 클래스를 씁니다.
 * position은 월드 좌표의 그림 가운데입니다. 무엇을 할지(이동·공격)는 Battle이 정하고,
 * 이 클래스는 체력과 애니메이션 상태만 관리합니다.
 */
class Fighter(
    val isEnemy: Boolean,
    val stats: CombatStats,
    frames: FighterFrames?,
    scale: Float,
    x: Float,
    val feetY: Float,
    val level: Int = 0,
    /** 승급 특성(우리 유닛만). */
    val traits: Set<Trait> = emptySet(),
    /** 적이면 어떤 적인지(보스 능력·보상에 씀). */
    val enemySpec: EnemySpec? = null,
) : GameObject(
    Vec2(x, feetY + Layout.FIGHTER_HEIGHT * scale / 2f),
    Vec2(Layout.FIGHTER_WIDTH * scale, Layout.FIGHTER_HEIGHT * scale),
) {
    private enum class Pose { IDLE, WALK, ATTACK, DEAD }

    val maxHp = stats.hp
    var hp = stats.hp
        private set
    var cooldownLeft = 0f
    /** 보스가 부하를 부를 때까지 남은 시간. */
    var summonLeft = enemySpec?.summonIntervalSeconds ?: 0f
    private var revived = false
    val baseDamage: Int get() = enemySpec?.baseDamage ?: 0
    val goldReward: Int get() = enemySpec?.goldReward ?: 0
    private var pose = Pose.IDLE
    private var attackPoseLeft = 0f
    private var hurtFlashLeft = 0f
    private var deadElapsed = 0f

    init {
        // frames가 null인 경우는 그림 없이 전투만 돌려 보는 테스트뿐입니다.
        if (frames != null) {
            val component = SpriteComponent(this, useObjectSize = true)
            component.addSprite(SpriteClip(frames.idle, secondsPerFrame = 0.22f).toAsset("Idle"))
            component.addSprite(SpriteClip(frames.walk, secondsPerFrame = 0.14f).toAsset("Walk"))
            component.addSprite(SpriteClip(frames.attack, secondsPerFrame = ATTACK_FRAME_SECONDS, looping = false).toAsset("Attack"))
            component.addSprite(SpriteClip(frames.dead, secondsPerFrame = 0.13f, looping = false).toAsset("Dead"))
            sprite = component
        }
        // 그림 칸에는 여백이 있어서 충돌 상자는 몸통 크기로 작게 잡습니다.
        collision = AABBCollisionComponent(transform, Vec2(size.x * 0.45f, size.y * 0.75f))
    }

    val isAlive: Boolean get() = pose != Pose.DEAD
    /** 쓰러지는 애니메이션까지 끝났는지. 끝나면 목록에서 지웁니다. */
    val isGone: Boolean get() = pose == Pose.DEAD && deadElapsed >= DEAD_SHOW_SECONDS

    fun walk(direction: Float, deltaTime: Float) {
        position.x += direction * stats.moveSpeed * deltaTime
        if (attackPoseLeft <= 0f) setPose(Pose.WALK)
    }

    fun stand() {
        if (attackPoseLeft <= 0f) setPose(Pose.IDLE)
    }

    /** 공격 동작을 처음부터 재생합니다. 실제 피해는 Battle이 줍니다. */
    fun playAttack() {
        attackPoseLeft = ATTACK_FRAME_SECONDS * 4
        setPose(Pose.ATTACK, restart = true)
    }

    /** 방어력만큼 줄이되 최소 1은 들어갑니다. 체력이 0이 되면 true를 돌려줍니다. */
    fun takeDamage(amount: Float): Boolean {
        if (!isAlive) return false
        hp -= (amount - stats.armor).coerceAtLeast(1f)
        hurtFlashLeft = 0.1f
        if (hp <= 0f && Trait.REVIVE in traits && !revived) {
            // 불사신: 처음 쓰러질 때 한 번 일어납니다.
            revived = true
            hp = maxHp * Traits.REVIVE_HP_RATIO
            return false
        }
        if (hp <= 0f) {
            hp = 0f
            setPose(Pose.DEAD, restart = true)
            return true
        }
        return false
    }

    fun heal(amount: Float) {
        if (isAlive) hp = (hp + amount).coerceAtMost(maxHp)
    }

    override fun update(deltaTime: Float) {
        super.update(deltaTime) // 애니메이션 프레임 진행
        cooldownLeft -= deltaTime
        hurtFlashLeft -= deltaTime
        if (!isAlive) deadElapsed += deltaTime
        if (attackPoseLeft > 0f) {
            attackPoseLeft -= deltaTime
            if (attackPoseLeft <= 0f && isAlive) setPose(Pose.IDLE)
        }
    }

    private fun setPose(next: Pose, restart: Boolean = false) {
        if (pose == Pose.DEAD) return
        if (pose == next && !restart) return
        pose = next
        val name = when (next) {
            Pose.IDLE -> "Idle"
            Pose.WALK -> "Walk"
            Pose.ATTACK -> "Attack"
            Pose.DEAD -> "Dead"
        }
        sprite?.setSprite(name, restart = true)
    }

    /** 월드 좌표에서 카메라 x를 빼서 화면에 그립니다. 적은 왼쪽을 보도록 좌우를 뒤집습니다. */
    fun drawAt(renderer: Renderer2D, cameraX: Float) {
        val screen = Vec2(position.x - cameraX, position.y)
        // 발밑 그림자
        renderer.drawRect(Vec2(screen.x, feetY + 0.004f), Vec2(size.x * 0.45f, 0.012f), SHADOW)
        val region = sprite?.currentRegion ?: return
        val tint = if (hurtFlashLeft > 0f) HURT_TINT else Palette.WHITE
        renderer.drawSprite(region, screen, size, tint = tint, flipX = isEnemy)
        if (!isAlive) return
        // 체력 막대(다쳤을 때만) + 우리 유닛은 레벨 점
        val top = position.y + size.y * 0.42f
        if (hp < maxHp) {
            val barWidth = size.x * 0.5f
            val ratio = (hp / maxHp).coerceIn(0f, 1f)
            renderer.drawRect(Vec2(screen.x, top), Vec2(barWidth, 0.01f), Palette.HP_BACK)
            renderer.drawRect(Vec2(screen.x - barWidth * (1f - ratio) / 2f, top), Vec2(barWidth * ratio, 0.01f),
                if (isEnemy) Palette.HP_ENEMY else Palette.HP_FRONT)
        }
        if (!isEnemy && level > 0) Icons.drawLevelPips(renderer, level, screen.x, top + 0.018f, size.x)
    }

    private companion object {
        const val ATTACK_FRAME_SECONDS = 0.07f
        /** 쓰러짐 4프레임(0.13초씩)을 보여 준 뒤 조금 더 남겨 둡니다. */
        const val DEAD_SHOW_SECONDS = 0.8f
        val SHADOW = Color(0f, 0f, 0f, 0.35f)
        val HURT_TINT = Color(1f, 0.55f, 0.55f)
    }
}
