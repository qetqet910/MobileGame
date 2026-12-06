package kr.ac.lecture.mobilegame.game.tactics

import kr.ac.lecture.mobilegame.foundation.component.SpriteComponent
import kr.ac.lecture.mobilegame.foundation.core.GameObject
import kr.ac.lecture.mobilegame.foundation.core.Vec2
import kr.ac.lecture.mobilegame.foundation.graphics.Renderer2D
import kr.ac.lecture.mobilegame.foundation.graphics.sprite.SpriteRegion
import kr.ac.lecture.mobilegame.game.sprite.SpriteClip

/** 타격 불꽃·물약 폭발·치료 같은 짧은 효과입니다. 한 번 재생하면 스스로 사라집니다. */
class Effect(x: Float, y: Float, frames: List<SpriteRegion>, width: Float) :
    GameObject(Vec2(x, y), Vec2(width, width * Layout.ASPECT)) {

    init {
        sprite = SpriteComponent(this, useObjectSize = true).apply {
            addSprite(SpriteClip(frames, secondsPerFrame = 0.07f, looping = false).toAsset("Play"))
        }
    }

    override fun update(deltaTime: Float) {
        super.update(deltaTime)
        if (sprite?.isFinished == true) active = false
    }

    fun drawAt(renderer: Renderer2D, cameraX: Float) {
        val region = sprite?.currentRegion ?: return
        renderer.drawSprite(region, Vec2(position.x - cameraX, position.y), size)
    }
}
